package com.haoze.nexus.bluetooth

class GamepadSender(
    private val sink: HidReportSink,
) {

    fun sendGamepadReport(
        buttonMask: Int,
        dpadMask: Int,
        leftXFloat: Float,
        leftYFloat: Float,
        rightXFloat: Float,
        rightYFloat: Float,
        mode: GamepadOutputMode = GamepadOutputMode.NATIVE_HAT,
    ) {
        val report = buildGamepadReport(
            buttonMask = buttonMask,
            dpadMask = dpadMask,
            leftX = leftXFloat,
            leftY = leftYFloat,
            rightX = rightXFloat,
            rightY = rightYFloat,
            mode = mode,
        )

        sink.sendReport(GamepadReport.ID, HidReportLabels.GAMEPAD, report.bytes)
    }

    fun releaseAll() {
        val report = GamepadReport()
        report.reset()
        sink.sendReport(GamepadReport.ID, HidReportLabels.GAMEPAD, report.bytes)
    }

}
