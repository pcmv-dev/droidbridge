package com.droidbridge.app

import com.droidbridge.app.net.LocalHttpServer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress

class LocalHttpServerTest {

    @Test
    fun `isPrivateAddress allows rfc1918 loopback tailscale and rejects public ips`() {
        assertTrue(LocalHttpServer.isPrivateAddress(InetAddress.getByName("127.0.0.1")))
        assertTrue(LocalHttpServer.isPrivateAddress(InetAddress.getByName("10.1.1.5")))
        assertTrue(LocalHttpServer.isPrivateAddress(InetAddress.getByName("172.16.0.10")))
        assertTrue(LocalHttpServer.isPrivateAddress(InetAddress.getByName("192.168.1.42")))
        assertTrue(LocalHttpServer.isPrivateAddress(InetAddress.getByName("100.64.0.4")))

        assertFalse(LocalHttpServer.isPrivateAddress(InetAddress.getByName("8.8.8.8")))
        assertFalse(LocalHttpServer.isPrivateAddress(InetAddress.getByName("1.1.1.1")))
        assertFalse(LocalHttpServer.isPrivateAddress(null))
    }

    @Test
    fun `verifyBearerAuth validates exact bearer token safely`() {
        assertTrue(LocalHttpServer.verifyBearerAuth("Bearer abc123secret", "abc123secret"))
        assertTrue(LocalHttpServer.verifyBearerAuth("bearer abc123secret", "abc123secret"))
        assertFalse(LocalHttpServer.verifyBearerAuth("Bearer wrong", "abc123secret"))
        assertFalse(LocalHttpServer.verifyBearerAuth("Basic abc123secret", "abc123secret"))
        assertFalse(LocalHttpServer.verifyBearerAuth(null, "abc123secret"))
        assertFalse(LocalHttpServer.verifyBearerAuth("Bearer abc", ""))
    }

    @Test
    fun `actionHandler supports suspend lambdas for POST routes`() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val server = LocalHttpServer(
            scope = scope,
            tokenProvider = { "tok" },
            statusJsonProvider = { "{}" },
            actionHandler = { _ ->
                kotlinx.coroutines.delay(1)
                true to null
            },
        )
        server.start(0)
        server.stop()
    }
}
