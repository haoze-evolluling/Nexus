package com.haoze.nexus.audio

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class PcConnectorTest {
    @Test(timeout = 5_000)
    fun cancellingHandshakeUnblocksConnector() {
        DatagramSocket(null).use { receiver ->
            receiver.bind(InetSocketAddress(InetAddress.getLoopbackAddress(), 0))
            receiver.soTimeout = 2_000
            val host = receiver.localAddress.hostAddress ?: "127.0.0.1"
            val pc = PcDevice("pc-1", "PC", host, receiver.localPort)
            val connector = PcConnector()
            val result = AtomicReference<PcConnector.ConnectResult>()
            val worker = thread(name = "test-handshake") {
                result.set(connector.request(pc, "phone-1", "Phone", AudioMode.SPEAKER, 10_000, false))
            }
            val request = DatagramPacket(ByteArray(128), 128)
            receiver.receive(request)
            assertEquals(ConnControl.KIND_REQUEST, ConnControl.decode(request.data, request.length)?.kind)

            connector.cancel()
            worker.join(2_000)

            assertFalse("cancelled handshake is still waiting for UDP", worker.isAlive)
            assertEquals(PcConnector.ConnectResult.Timeout, result.get())
        }
    }
}
