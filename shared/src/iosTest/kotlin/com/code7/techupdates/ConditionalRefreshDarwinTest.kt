@file:OptIn(ExperimentalForeignApi::class, ExperimentalCoroutinesApi::class, DelicateCoroutinesApi::class)

package com.code7.techupdates

import com.code7.techupdates.data.ServedRequest
import com.code7.techupdates.data.TEST_ETAG
import com.code7.techupdates.data.TEST_FEED
import com.code7.techupdates.data.assertSecondRefreshKeepsStories
import com.code7.techupdates.data.local.createAppDatabase
import com.code7.techupdates.data.remote.uncachedDarwinEngine
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.convert
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.sizeOf
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.newSingleThreadContext
import kotlinx.coroutines.runBlocking
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.NSUUID
import platform.posix.AF_INET
import platform.posix.SOCK_STREAM
import platform.posix.accept
import platform.posix.bind
import platform.posix.close
import platform.posix.getsockname
import platform.posix.listen
import platform.posix.recv
import platform.posix.send
import platform.posix.shutdown
import platform.posix.sockaddr_in
import platform.posix.socket
import platform.posix.socklen_tVar
import kotlin.concurrent.AtomicReference
import kotlin.test.Test
import kotlin.test.assertTrue

/** 127.0.0.1 as it lies in memory on a little-endian device. */
private const val LOOPBACK = 0x0100007Fu

/** As OkHttp's test, with NSURLSession: its cache must not answer for the server or hide the 304. */
class ConditionalRefreshDarwinTest {
    @Test
    fun secondRefreshSendsIfNoneMatch_anda304KeepsTheStories() =
        runBlocking {
            val log = AtomicReference(emptyList<ServedRequest>())
            val (server, port) = listenOnLoopback()
            val thread = newSingleThreadContext("feed-server")
            CoroutineScope(thread).launch { serve(server, log) }
            val engine =
                uncachedDarwinEngine {
                    configureRequest { setURL(NSURL.URLWithString("http://127.0.0.1:$port/rss")) }
                }
            val db = createAppDatabase(NSTemporaryDirectory() + NSUUID().UUIDString + "-304.db")
            try {
                assertSecondRefreshKeepsStories(db, engine) { log.value }
            } finally {
                shutdown(server, 2)
                close(server)
                db.close()
                thread.close()
            }
        }

    private fun listenOnLoopback(): Pair<Int, Int> =
        memScoped {
            val server = socket(AF_INET, SOCK_STREAM, 0)
            val address = alloc<sockaddr_in>()
            address.sin_family = AF_INET.convert()
            address.sin_addr.s_addr = LOOPBACK
            address.sin_port = 0u
            assertTrue(bind(server, address.ptr.reinterpret(), sizeOf<sockaddr_in>().convert()) == 0)
            assertTrue(listen(server, 2) == 0)
            val length = alloc<socklen_tVar>()
            length.value = sizeOf<sockaddr_in>().convert()
            assertTrue(getsockname(server, address.ptr.reinterpret(), length.ptr) == 0)
            val raw = address.sin_port.toInt()
            server to (((raw and 0xFF) shl 8) or ((raw shr 8) and 0xFF))
        }

    private fun serve(
        server: Int,
        log: AtomicReference<List<ServedRequest>>,
    ) {
        while (true) {
            val client = accept(server, null, null)
            if (client < 0) return
            val sent = header(readHead(client), "If-None-Match")
            val answer =
                if (sent == TEST_ETAG) {
                    "HTTP/1.1 304 Not Modified\r\nETag: $TEST_ETAG\r\nConnection: close\r\n\r\n"
                } else {
                    "HTTP/1.1 200 OK\r\nContent-Type: application/rss+xml\r\nETag: $TEST_ETAG\r\n" +
                        "Content-Length: ${TEST_FEED.encodeToByteArray().size}\r\nConnection: close\r\n\r\n$TEST_FEED"
                }
            log.value += ServedRequest(sent, if (sent == TEST_ETAG) 304 else 200)
            answer.encodeToByteArray().usePinned { send(client, it.addressOf(0), it.get().size.convert(), 0) }
            close(client)
        }
    }

    private fun readHead(client: Int): String {
        val buffer = ByteArray(4096)
        var head = ""
        while ("\r\n\r\n" !in head) {
            val read = buffer.usePinned { recv(client, it.addressOf(0), buffer.size.convert(), 0) }.toInt()
            if (read <= 0) break
            head += buffer.decodeToString(0, read)
        }
        return head
    }

    private fun header(
        head: String,
        name: String,
    ) = head
        .split("\r\n")
        .firstOrNull { it.startsWith("$name:", ignoreCase = true) }
        ?.substringAfter(':')
        ?.trim()
}
