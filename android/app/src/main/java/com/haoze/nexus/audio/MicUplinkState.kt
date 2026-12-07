package com.haoze.nexus.audio

import kotlinx.coroutines.flow.MutableStateFlow

object MicUplinkBus {
    val active = MutableStateFlow(false)

    val errorRes = MutableStateFlow<Int?>(null)
}
