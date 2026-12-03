package com.haoze.nexus.bluetooth

/**
 * 虚拟时钟调度器：测试里不产生真实等待，并保证任务按时间、提交顺序执行。
 */
internal class ManualHidScheduler : HidScheduler {

    private data class Task(
        val sequence: Long,
        val at: Long,
        val token: Any?,
        val action: () -> Unit,
    )

    private var now = 0L
    private var sequence = 0L
    private val tasks = mutableListOf<Task>()

    override fun now(): Long = now

    override fun isOnSchedulerThread(): Boolean = true

    override fun post(action: () -> Unit) {
        action()
    }

    override fun postDelayed(delayMs: Long, token: Any, action: () -> Unit) {
        tasks += Task(sequence++, now + delayMs.coerceAtLeast(0L), token, action)
    }

    override fun cancel(token: Any) {
        tasks.removeAll { it.token === token }
    }

    fun advanceBy(millis: Long) {
        val deadline = now + millis
        while (true) {
            val next = tasks
                .filter { it.at <= deadline }
                .minWithOrNull(compareBy<Task>({ it.at }, { it.sequence }))
                ?: break
            tasks.remove(next)
            now = next.at
            next.action()
        }
        now = deadline
    }

    fun advanceToNext() {
        val next = tasks.minWithOrNull(compareBy<Task>({ it.at }, { it.sequence })) ?: return
        advanceBy(next.at - now)
    }
}
