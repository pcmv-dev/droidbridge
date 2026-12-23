package com.droidbridge.app.net

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.charset.StandardCharsets
import java.security.MessageDigest

class LocalHttpServer(
    private val scope: CoroutineScope,
    private val tokenProvider: () -> String,
    private val statusJsonProvider: () -> String,
    private val actionHandler: suspend (action: String) -> Pair<Boolean, String?>,
) {
    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null
    private var boundPort: Int = -1

    @Synchronized
    fun start(port: Int) {
        if (acceptJob?.isActive == true && boundPort == port) return
        stop()
        runCatching {
            val socket = ServerSocket(port)
            serverSocket = socket
            boundPort = port
            acceptJob = scope.launch(Dispatchers.IO) {
                while (isActive && !socket.isClosed) {
                    val client = runCatching { socket.accept() }.getOrNull() ?: break
                    launch(Dispatchers.IO) {
                        handleClient(client)
                    }
                }
            }
        }
    }

    @Synchronized
    fun stop() {
        acceptJob?.cancel()
        acceptJob = null
        boundPort = -1
        runCatching { serverSocket?.close() }
        serverSocket = null
    }

    private suspend fun handleClient(client: Socket) {
        client.use { sock ->
            sock.soTimeout = 5000
            val remoteAddr = sock.inetAddress
            if (!isPrivateAddress(remoteAddr)) {
                writeResponse(sock, 403, "Forbidden", """{"ok":false,"error":"LAN clients only"}""")
                return
            }

            val reader = BufferedReader(InputStreamReader(sock.getInputStream(), StandardCharsets.UTF_8))
            val requestLine = reader.readLine() ?: return
            val parts = requestLine.trim().split(Regex("\\s+"))
            if (parts.size < 2) {
                writeResponse(sock, 400, "Bad Request", """{"ok":false,"error":"Malformed request"}""")
                return
            }

            val method = parts[0].uppercase()
            val path = parts[1].substringBefore("?")

            val headers = linkedMapOf<String, String>()
            while (true) {
                val line = reader.readLine() ?: break
                if (line.isEmpty()) break
                val colon = line.indexOf(':')
                if (colon > 0) {
                    headers[line.substring(0, colon).trim().lowercase()] =
                        line.substring(colon + 1).trim()
                }
            }

            val expectedToken = tokenProvider()
            if (!verifyBearerAuth(headers["authorization"], expectedToken)) {
                writeResponse(sock, 401, "Unauthorized", """{"ok":false,"error":"Unauthorized"}""")
                return
            }

            when {
                method == "GET" && path == "/status" -> {
                    writeResponse(sock, 200, "OK", statusJsonProvider())
                }

                method == "POST" && path in ROUTE_TO_ACTION -> {
                    val action = ROUTE_TO_ACTION.getValue(path)
                    val (ok, error) = actionHandler(action)
                    val body = JSONObject()
                        .put("ok", ok)
                        .put("action", action)
                        .put("error", error ?: JSONObject.NULL)
                        .toString()
                    writeResponse(sock, if (ok) 200 else 500, if (ok) "OK" else "Internal Server Error", body)
                }

                else -> {
                    writeResponse(sock, 404, "Not Found", """{"ok":false,"error":"Unknown endpoint"}""")
                }
            }
        }
    }

    private fun writeResponse(sock: Socket, code: Int, reason: String, jsonBody: String) {
        val bytes = jsonBody.toByteArray(StandardCharsets.UTF_8)
        val writer = OutputStreamWriter(sock.getOutputStream(), StandardCharsets.UTF_8)
        writer.write("HTTP/1.1 $code $reason\r\n")
        writer.write("Content-Type: application/json; charset=utf-8\r\n")
        writer.write("Content-Length: ${bytes.size}\r\n")
        writer.write("Connection: close\r\n\r\n")
        writer.write(jsonBody)
        writer.flush()
    }

    companion object {
        private val ROUTE_TO_ACTION = mapOf(
            "/screen/wake" to "screen_wake",
            "/screen/sleep" to "screen_sleep",
            "/blackout/on" to "blackout_on",
            "/blackout/off" to "blackout_off",
            "/app/launch" to "launch_app",
        )

        fun isPrivateAddress(addr: InetAddress?): Boolean {
            if (addr == null) return false
            if (addr.isLoopbackAddress || addr.isLinkLocalAddress || addr.isSiteLocalAddress) {
                return true
            }
            val bytes = addr.address
            if (addr is Inet4Address && bytes.size == 4) {
                val b0 = bytes[0].toInt() and 0xFF
                val b1 = bytes[1].toInt() and 0xFF
                if (b0 == 10 || b0 == 127) return true
                if (b0 == 172 && b1 in 16..31) return true
                if (b0 == 192 && b1 == 168) return true
                // Tailscale CGNAT range 100.64.0.0/10
                if (b0 == 100 && b1 in 64..127) return true
            }
            if (addr is Inet6Address && bytes.size == 16) {
                val b0 = bytes[0].toInt() and 0xFF
                if ((b0 and 0xFE) == 0xFC) return true // fc00::/7 ULA
            }
            return false
        }

        fun verifyBearerAuth(authHeader: String?, expectedToken: String): Boolean {
            if (expectedToken.isBlank() || authHeader.isNullOrBlank()) return false
            val trimmed = authHeader.trim()
            if (!trimmed.startsWith("Bearer ", ignoreCase = true)) return false
            val provided = trimmed.substring(7).trim()
            if (provided.isEmpty()) return false
            return MessageDigest.isEqual(
                provided.toByteArray(StandardCharsets.UTF_8),
                expectedToken.toByteArray(StandardCharsets.UTF_8),
            )
        }
    }
}
