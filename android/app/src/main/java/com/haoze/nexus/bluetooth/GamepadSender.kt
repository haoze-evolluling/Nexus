package com.haoze.nexus.bluetooth

/**
 * Sends HID gamepad reports via [HidReportSink].
 * Report layout matches the gamepad descriptor (Report ID 4):
 * 19 buttons + 1-byte Hat switch + 5 unsigned 16-bit axes (X, Y, Z, Rz, Rx).
 */
class GamepadSender(
    private val sink: HidReportSink,
) {

    /**
     * Send a full gamepad state report (thread-safe: builds a local report instance).
     * @param buttonMask Bitmask of pressed buttons (bit index 0..15)
     * @param dpadMask D-Pad bitmask (1=Up, 2=Down, 4=Left, 8=Right)
     * @param leftXFloat Left stick X, normalized -1..1
     * @param leftYFloat Left stick Y, normalized -1..1
     * @param rightXFloat Right stick X, normalized -1..1
     * @param rightYFloat Right stick Y, normalized -1..1
     * @param mode D-Pad 与右摇杆的输出模式，见 [GamepadOutputMode]。
     */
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

        // Android 的 sendReport 会自行前置 Report ID，这里必须把第 0 字节剥掉
        sink.send(
            reportId = GamepadReport.ID,
            payload = report.bytes.copyOfRange(1, report.bytes.size),
            label = HidReportLabels.GAMEPAD,
        )
    }

    /** 页面离开时回中并松开所有按键，避免主机侧摇杆保持最后一个方向。 */
    fun releaseAll() {
        val report = GamepadReport()
        report.reset()
        sink.send(
            reportId = GamepadReport.ID,
            payload = report.bytes.copyOfRange(1, report.bytes.size),
            label = HidReportLabels.GAMEPAD,
        )
    }

}
