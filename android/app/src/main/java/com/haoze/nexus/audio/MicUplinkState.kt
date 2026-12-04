package com.haoze.nexus.audio

import kotlinx.coroutines.flow.MutableStateFlow

/** 手机麦克风上行状态，供无线音频页展示。 */
object MicUplinkBus {
    val active = MutableStateFlow(false)

    /** 最近一次失败原因（字符串资源 ID），成功启动时清空。 */
    val errorRes = MutableStateFlow<Int?>(null)
}
