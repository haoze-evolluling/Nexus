package com.haoze.nexus.bluetooth

import java.util.concurrent.CopyOnWriteArraySet

/**
 * Manages listeners and dispatches events for Bluetooth HID connection,
 * registration, send errors, and profile changes.
 */
class HidEventManager {
    private val connectionStateListeners = CopyOnWriteArraySet<(Boolean, String?) -> Unit>()
    private val registrationStateListeners = CopyOnWriteArraySet<(Boolean) -> Unit>()
    private val hidSupportedListeners = CopyOnWriteArraySet<(Boolean) -> Unit>()
    private val registrationFailedListeners = CopyOnWriteArraySet<() -> Unit>()
    private val sendErrorListeners = CopyOnWriteArraySet<(String) -> Unit>()
    private val profileListeners = CopyOnWriteArraySet<(HidProfile) -> Unit>()
    private val profileSwitchingListeners = CopyOnWriteArraySet<(Boolean) -> Unit>()
    private val connectionFailureListeners = CopyOnWriteArraySet<(String) -> Unit>()

    fun addOnConnectionStateChangedListener(listener: (Boolean, String?) -> Unit) {
        connectionStateListeners.add(listener)
    }

    fun removeOnConnectionStateChangedListener(listener: (Boolean, String?) -> Unit) {
        connectionStateListeners.remove(listener)
    }

    fun addOnRegistrationStateChangedListener(listener: (Boolean) -> Unit) {
        registrationStateListeners.add(listener)
    }

    fun removeOnRegistrationStateChangedListener(listener: (Boolean) -> Unit) {
        registrationStateListeners.remove(listener)
    }

    fun addOnHidSupportedListener(listener: (Boolean) -> Unit) {
        hidSupportedListeners.add(listener)
    }

    fun removeOnHidSupportedListener(listener: (Boolean) -> Unit) {
        hidSupportedListeners.remove(listener)
    }

    fun addOnRegistrationFailedListener(listener: () -> Unit) {
        registrationFailedListeners.add(listener)
    }

    fun removeOnRegistrationFailedListener(listener: () -> Unit) {
        registrationFailedListeners.remove(listener)
    }

    fun addOnSendErrorListener(listener: (String) -> Unit) {
        sendErrorListeners.add(listener)
    }

    fun removeOnSendErrorListener(listener: (String) -> Unit) {
        sendErrorListeners.remove(listener)
    }

    fun addOnProfileChangedListener(listener: (HidProfile) -> Unit) {
        profileListeners.add(listener)
    }

    fun removeOnProfileChangedListener(listener: (HidProfile) -> Unit) {
        profileListeners.remove(listener)
    }

    fun addOnProfileSwitchingListener(listener: (Boolean) -> Unit) {
        profileSwitchingListeners.add(listener)
    }

    fun removeOnProfileSwitchingListener(listener: (Boolean) -> Unit) {
        profileSwitchingListeners.remove(listener)
    }

    fun addOnConnectionFailureListener(listener: (String) -> Unit) {
        connectionFailureListeners.add(listener)
    }

    fun removeOnConnectionFailureListener(listener: (String) -> Unit) {
        connectionFailureListeners.remove(listener)
    }

    fun notifyConnectionStateChanged(isConnected: Boolean, deviceName: String?) {
        connectionStateListeners.forEach { it(isConnected, deviceName) }
    }

    fun notifyRegistrationStateChanged(isRegistered: Boolean) {
        registrationStateListeners.forEach { it(isRegistered) }
    }

    fun notifyHidSupported(isSupported: Boolean) {
        hidSupportedListeners.forEach { it(isSupported) }
    }

    fun notifyRegistrationFailed() {
        registrationFailedListeners.forEach { it() }
    }

    fun notifySendError(message: String) {
        sendErrorListeners.forEach { it(message) }
    }

    fun notifyProfileChanged(profile: HidProfile) {
        profileListeners.forEach { it(profile) }
    }

    fun notifyProfileSwitching(switching: Boolean) {
        profileSwitchingListeners.forEach { it(switching) }
    }

    fun notifyConnectionFailure(message: String) {
        connectionFailureListeners.forEach { it(message) }
    }

    fun clear() {
        connectionStateListeners.clear()
        registrationStateListeners.clear()
        hidSupportedListeners.clear()
        registrationFailedListeners.clear()
        sendErrorListeners.clear()
        profileListeners.clear()
        profileSwitchingListeners.clear()
        connectionFailureListeners.clear()
    }
}
