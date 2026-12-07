package com.haoze.nexus.bluetooth

class MouseSender(
    private val sink: HidReportSink,
) {

    private fun sendReportLocal(report: MouseReport) {
        sink.sendReport(MouseReport.ID, HidReportLabels.MOUSE, report.bytes)
    }

    @Synchronized
    fun sendMouseMove(dx: Int, dy: Int) = sendMouseMoveWithButtons(dx, dy)

    @Synchronized
    fun sendMouseMoveWithButtons(dx: Int, dy: Int, leftButton: Boolean = false, rightButton: Boolean = false, middleButton: Boolean = false) {
        val report = MouseReport()
        report.leftButton = leftButton
        report.rightButton = rightButton
        report.middleButton = middleButton
        report.deltaX = dx.coerceIn(-127, 127).toByte()
        report.deltaY = dy.coerceIn(-127, 127).toByte()
        sendReportLocal(report)
    }

    @Synchronized
    fun sendMouseClick(button: Int) {
        val press = MouseReport()
        when (button) {
            MouseReport.BUTTON_LEFT -> press.leftButton = true
            MouseReport.BUTTON_RIGHT -> press.rightButton = true
            MouseReport.BUTTON_MIDDLE -> press.middleButton = true
        }
        sendReportLocal(press)
        val release = MouseReport()
        sendReportLocal(release)
    }

    @Synchronized
    fun sendMouseScroll(vAmount: Int, hAmount: Int = 0) {
        if (vAmount == 0 && hAmount == 0) return
        val report = MouseReport()
        report.wheel = vAmount.coerceIn(-127, 127).toByte()
        report.horizontalWheel = hAmount.coerceIn(-127, 127).toByte()
        sendReportLocal(report)
        val clear = MouseReport()
        sendReportLocal(clear)
    }

    @Synchronized
    fun releaseAll() {
        sendReportLocal(MouseReport())
    }
}
