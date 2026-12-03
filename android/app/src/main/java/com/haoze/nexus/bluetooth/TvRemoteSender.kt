package com.haoze.nexus.bluetooth

/**
 * Sends Bluetooth HID reports for TV remote control.
 *
 * Mapping strategy targets Android TV / set-top boxes:
 *   - D-pad and OK use keyboard reports (arrows + Enter) for maximum compatibility.
 *   - System/media functions use Consumer Control reports (volume, mute, power,
 *     home, back, voice assistant) as expected by Android's input system.
 *
 * HID transmissions go through [HidReportSink]; this class only handles timing.
 */
class TvRemoteSender(
    private val sink: HidReportSink,
    private val keyboardSender: KeyboardSender,
) {

    /** D-pad up */
    fun sendUp() = sendKeyboardKey(KeyboardSender.KEY_UP)

    /** D-pad down */
    fun sendDown() = sendKeyboardKey(KeyboardSender.KEY_DOWN)

    /** D-pad left */
    fun sendLeft() = sendKeyboardKey(KeyboardSender.KEY_LEFT)

    /** D-pad right */
    fun sendRight() = sendKeyboardKey(KeyboardSender.KEY_RIGHT)

    /** OK / Select / Enter */
    fun sendConfirm() = sendKeyboardKey(KeyboardSender.KEY_ENTER)

    /** Back (Android TV typically maps keyboard ESC to KEYCODE_BACK) */
    fun sendBack() = sendKeyboardKey(KeyboardSender.KEY_ESC)

    /** Home */
    fun sendHome() = sendConsumer(ConsumerReport.USAGE_AC_HOME)

    /** Voice assistant / search (AC Search is what Google TV remotes send) */
    fun sendAssistant() = sendConsumer(ConsumerReport.USAGE_AC_SEARCH)

    /** Mute toggle */
    fun sendMute() = sendConsumer(ConsumerReport.USAGE_MUTE)

    /** Volume up */
    fun sendVolumeUp() = sendConsumer(ConsumerReport.USAGE_VOLUME_UP)

    /** Volume down */
    fun sendVolumeDown() = sendConsumer(ConsumerReport.USAGE_VOLUME_DOWN)

    /** Power */
    fun sendPower() = sendConsumer(ConsumerReport.USAGE_POWER)

    /** Play/Pause */
    fun sendPlayPause() = sendConsumer(ConsumerReport.USAGE_PLAY_PAUSE)

    /** Next track */
    fun sendNext() = sendConsumer(ConsumerReport.USAGE_NEXT)

    /** Previous track */
    fun sendPrevious() = sendConsumer(ConsumerReport.USAGE_PREVIOUS)

    /** Stop */
    fun sendStop() = sendConsumer(ConsumerReport.USAGE_STOP)

    private fun sendKeyboardKey(keyCode: Byte) {
        Thread {
            keyboardSender.sendKeyPress(0x00, keyCode, PRESS_DURATION_MS)
        }.start()
    }

    private fun sendConsumer(usage: Int) {
        Thread {
            val press = ConsumerReport()
            press.usage = usage
            sendConsumerReport(press)

            Thread.sleep(PRESS_DURATION_MS)

            val release = ConsumerReport()
            sendConsumerReport(release)
        }.start()
    }

    private fun sendConsumerReport(report: ConsumerReport) {
        sink.send(
            reportId = ConsumerReport.ID,
            payload = report.bytes.copyOfRange(1, report.bytes.size),
            label = HidReportLabels.CONSUMER,
        )
    }

    companion object {
        private const val PRESS_DURATION_MS = 50L
    }
}
