package com.haoze.nexus.bluetooth

class TvRemoteSender(
    private val sink: HidReportSink,
    private val keyboardSender: KeyboardSender,
) {

    fun sendUp() = sendKeyboardKey(KeyboardSender.KEY_UP)

    fun sendDown() = sendKeyboardKey(KeyboardSender.KEY_DOWN)

    fun sendLeft() = sendKeyboardKey(KeyboardSender.KEY_LEFT)

    fun sendRight() = sendKeyboardKey(KeyboardSender.KEY_RIGHT)

    fun sendConfirm() = sendKeyboardKey(KeyboardSender.KEY_ENTER)

    fun sendBack() = sendKeyboardKey(KeyboardSender.KEY_ESC)

    fun sendHome() = sendConsumer(ConsumerReport.USAGE_AC_HOME)

    fun sendAssistant() = sendConsumer(ConsumerReport.USAGE_AC_SEARCH)

    fun sendMute() = sendConsumer(ConsumerReport.USAGE_MUTE)

    fun sendVolumeUp() = sendConsumer(ConsumerReport.USAGE_VOLUME_UP)

    fun sendVolumeDown() = sendConsumer(ConsumerReport.USAGE_VOLUME_DOWN)

    fun sendPower() = sendConsumer(ConsumerReport.USAGE_POWER)

    fun sendPlayPause() = sendConsumer(ConsumerReport.USAGE_PLAY_PAUSE)

    fun sendNext() = sendConsumer(ConsumerReport.USAGE_NEXT)

    fun sendPrevious() = sendConsumer(ConsumerReport.USAGE_PREVIOUS)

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
        sink.sendReport(ConsumerReport.ID, HidReportLabels.CONSUMER, report.bytes)
    }

    companion object {
        private const val PRESS_DURATION_MS = 50L
    }
}
