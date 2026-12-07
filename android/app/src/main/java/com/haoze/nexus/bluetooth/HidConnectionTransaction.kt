package com.haoze.nexus.bluetooth

internal enum class HostLinkState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    DISCONNECTING,
}

internal enum class HidConnectionResult {
    CONNECTED,
    COMMAND_REJECTED,
    TIMED_OUT,
    DISCONNECT_TIMED_OUT,
    HOST_ALREADY_CONNECTED,
    NOT_REGISTERED,
    CANCELLED,
}

internal data class HidConnectRequest(
    val address: String,
    val requireFreshConnection: Boolean = false,
    val allowHostSwitch: Boolean = true,
    val isAutomatic: Boolean = false,
    val onAttempt: (Int) -> Unit = {},
    val onResult: (HidConnectionResult) -> Unit,
)

internal interface HidConnectionFacade {
    fun state(address: String): HostLinkState

    fun busyAddresses(): List<String>

    val isRegistered: Boolean

    fun connect(address: String): Boolean

    fun disconnect(address: String): Boolean
}

internal class HidConnectionTransaction(
    private val facade: HidConnectionFacade,
    private val scheduler: HidScheduler,
    private val connectionTimeoutMs: Long = 8_000L,
    private val disconnectTimeoutMs: Long = 3_000L,
    private val retryDelayMs: Long = 500L,
    private val maxAttempts: Int = 2,
    private val pollIntervalMs: Long = 50L,
) {
    private sealed interface Operation {
        data class Connect(val request: HidConnectRequest) : Operation
        data class DisconnectAll(val onResult: (Boolean) -> Unit) : Operation
    }

    private val pollToken = Any()
    private val retryToken = Any()

    private var active: Operation? = null
    private var pending: Operation? = null
    private var closed = false
    private var cancelActive = false

    fun requestConnect(request: HidConnectRequest) = scheduler.post {
        if (closed) return@post
        if (request.isAutomatic) {
            if (active != null || pending != null) return@post
        } else if (active is Operation.Connect) {
            cancelActive = true
        }
        pending = Operation.Connect(request)
        startNext()
    }

    fun requestDisconnectAll(onResult: (Boolean) -> Unit) = scheduler.post {
        if (closed) {
            onResult(false)
            return@post
        }
        if (active is Operation.Connect) cancelActive = true
        pending = Operation.DisconnectAll(onResult)
        startNext()
    }

    fun shutdown() = scheduler.post {
        closed = true
        active = null
        pending = null
        cancelActive = true
        scheduler.cancel(pollToken)
        scheduler.cancel(retryToken)
    }

    private fun startNext() {
        if (closed || active != null) return
        val next = pending ?: return
        pending = null
        active = next
        when (next) {
            is Operation.Connect -> ConnectRun(next).start()
            is Operation.DisconnectAll -> startDisconnectAll(next)
        }
    }

    private fun finishActive() {
        active = null
        cancelActive = false
        startNext()
    }

    private fun isOwnerActive(owner: Operation): Boolean =
        !closed && active === owner && (owner !is Operation.Connect || !cancelActive)

    private fun startDisconnectAll(operation: Operation.DisconnectAll) {
        val busy = facade.busyAddresses()
        if (busy.isEmpty()) {
            operation.onResult(true)
            finishActive()
            return
        }
        disconnectSequentially(operation, busy, 0) { ok ->
            operation.onResult(ok && facade.busyAddresses().isEmpty())
            finishActive()
        }
    }

    private fun disconnectSequentially(
        owner: Operation,
        addresses: List<String>,
        index: Int,
        onDone: (Boolean) -> Unit,
    ) {
        if (!isOwnerActive(owner)) return onDone(false)
        if (index >= addresses.size) return onDone(true)

        val address = addresses[index]
        if (facade.state(address) == HostLinkState.DISCONNECTED) {
            disconnectSequentially(owner, addresses, index + 1, onDone)
            return
        }
        if (facade.state(address) != HostLinkState.DISCONNECTING) {
            runCatching { facade.disconnect(address) }
        }
        awaitState(
            owner = owner,
            address = address,
            targets = setOf(HostLinkState.DISCONNECTED),
            timeoutMs = disconnectTimeoutMs,
        ) { state ->
            if (state == HostLinkState.DISCONNECTED) {
                disconnectSequentially(owner, addresses, index + 1, onDone)
            } else {
                onDone(false)
            }
        }
    }

    private fun awaitState(
        owner: Operation,
        address: String,
        targets: Set<HostLinkState>,
        timeoutMs: Long,
        onDone: (HostLinkState?) -> Unit,
    ) {
        val deadline = scheduler.now() + timeoutMs
        fun poll() {
            if (!isOwnerActive(owner)) {
                onDone(null)
                return
            }
            val state = facade.state(address)
            if (state in targets) {
                onDone(state)
                return
            }
            if (scheduler.now() >= deadline) {
                onDone(null)
                return
            }
            scheduler.postDelayed(pollIntervalMs, pollToken) { poll() }
        }
        poll()
    }

    private inner class ConnectRun(private val operation: Operation.Connect) {
        private val request = operation.request
        private var lastResult = HidConnectionResult.COMMAND_REJECTED

        fun start() {
            if (!facade.isRegistered) {
                complete(HidConnectionResult.NOT_REGISTERED)
                return
            }
            if (facade.state(request.address) == HostLinkState.CONNECTED) {
                complete(HidConnectionResult.CONNECTED)
                return
            }
            if (!request.requireFreshConnection) {
                attempt(1)
                return
            }
            val busy = facade.busyAddresses()
            if (busy.isEmpty()) {
                attempt(1)
            } else {
                disconnectSequentially(operation, busy, 0) { ok ->
                    if (!isOwnerActive(operation)) {
                        complete(HidConnectionResult.CANCELLED)
                    } else if (ok) {
                        attempt(1)
                    } else {
                        complete(HidConnectionResult.DISCONNECT_TIMED_OUT)
                    }
                }
            }
        }

        private fun attempt(n: Int) {
            if (!isOwnerActive(operation)) {
                complete(HidConnectionResult.CANCELLED)
                return
            }
            if (facade.state(request.address) == HostLinkState.CONNECTED) {
                complete(HidConnectionResult.CONNECTED)
                return
            }
            if (n > maxAttempts) {
                complete(lastResult)
                return
            }

            request.onAttempt(n)
            val others = facade.busyAddresses().filter { it != request.address }
            if (others.isNotEmpty() && !request.allowHostSwitch) {
                complete(HidConnectionResult.HOST_ALREADY_CONNECTED)
                return
            }
            disconnectSequentially(operation, others, 0) { ok ->
                if (!isOwnerActive(operation)) {
                    complete(HidConnectionResult.CANCELLED)
                    return@disconnectSequentially
                }
                if (!ok) {
                    complete(HidConnectionResult.DISCONNECT_TIMED_OUT)
                    return@disconnectSequentially
                }
                when (facade.state(request.address)) {
                    HostLinkState.CONNECTING -> awaitTarget(n)
                    HostLinkState.CONNECTED -> complete(HidConnectionResult.CONNECTED)
                    else -> {
                        val accepted = runCatching { facade.connect(request.address) }.getOrDefault(false)
                        if (accepted) {
                            lastResult = HidConnectionResult.TIMED_OUT
                            awaitTarget(n)
                        } else {
                            lastResult = HidConnectionResult.COMMAND_REJECTED
                            retry(n)
                        }
                    }
                }
            }
        }

        private fun awaitTarget(n: Int) {
            awaitState(
                owner = operation,
                address = request.address,
                targets = setOf(HostLinkState.CONNECTED, HostLinkState.DISCONNECTED),
                timeoutMs = connectionTimeoutMs,
            ) { state ->
                if (state == HostLinkState.CONNECTED) {
                    complete(HidConnectionResult.CONNECTED)
                } else {
                    lastResult = HidConnectionResult.TIMED_OUT
                    retry(n)
                }
            }
        }

        private fun retry(n: Int) {
            if (n >= maxAttempts) {
                complete(lastResult)
                return
            }
            if (!isOwnerActive(operation)) {
                complete(HidConnectionResult.CANCELLED)
                return
            }
            scheduler.postDelayed(retryDelayMs * n, retryToken) {
                if (isOwnerActive(operation)) attempt(n + 1)
            }
        }

        private fun complete(result: HidConnectionResult) {
            if (closed) return
            request.onResult(result)
            finishActive()
        }
    }
}
