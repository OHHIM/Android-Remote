package com.androidremote.app.tv

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.ServerSocket

class TcpReachableTest {
    @Test
    fun `a listening port is reachable`() {
        ServerSocket(0).use { server ->
            assertTrue(tcpReachable("127.0.0.1", server.localPort, null, 1_000))
        }
    }

    @Test
    fun `a refused Wi-Fi bind still finds the TV over the default route`() {
        // The phone's log: "Binding socket to network 113 failed: EPERM" while the TV took keys.
        ServerSocket(0).use { server ->
            val refusingBind: (java.net.Socket) -> Unit = { throw java.net.SocketException("Binding socket to network 113 failed: EPERM") }
            assertTrue(tcpReachable("127.0.0.1", server.localPort, 1_000, bind = refusingBind))
        }
    }

    @Test
    fun `a closed port is not`() {
        val port = ServerSocket(0).use { it.localPort }
        assertFalse(tcpReachable("127.0.0.1", port, null, 1_000))
    }
}
