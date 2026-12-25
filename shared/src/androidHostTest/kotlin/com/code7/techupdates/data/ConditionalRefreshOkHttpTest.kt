package com.code7.techupdates.data

import com.code7.techupdates.data.local.inMemoryDb
import io.ktor.client.engine.okhttp.OkHttp
import okhttp3.Interceptor
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.net.InetAddress
import java.net.ServerSocket
import java.util.Collections
import kotlin.concurrent.thread

@RunWith(RobolectricTestRunner::class)
class ConditionalRefreshOkHttpTest {
    @Test
    fun secondRefreshSendsIfNoneMatch_anda304KeepsTheStories() {
        val log = Collections.synchronizedList(mutableListOf<ServedRequest>())
        val server = ServerSocket(0, 2, InetAddress.getByName("127.0.0.1"))
        thread(isDaemon = true) { serve(server, log) }
        val toServer =
            Interceptor { chain ->
                val url =
                    chain
                        .request()
                        .url
                        .newBuilder()
                        .scheme("http")
                        .host("127.0.0.1")
                        .port(server.localPort)
                        .build()
                chain.proceed(
                    chain
                        .request()
                        .newBuilder()
                        .url(url)
                        .build(),
                )
            }
        val db = inMemoryDb()
        try {
            kotlinx.coroutines.runBlocking {
                assertSecondRefreshKeepsStories(db, OkHttp.create { addInterceptor(toServer) }) { log.toList() }
            }
        } finally {
            server.close()
            db.close()
        }
    }

    private fun serve(
        server: ServerSocket,
        log: MutableList<ServedRequest>,
    ) {
        while (!server.isClosed) {
            val socket = runCatching { server.accept() }.getOrNull() ?: return
            socket.use {
                val reader = it.getInputStream().bufferedReader()
                val head = generateSequence { reader.readLine()?.takeIf(String::isNotEmpty) }.toList()
                val sent =
                    head
                        .firstOrNull { line -> line.startsWith("If-None-Match:", ignoreCase = true) }
                        ?.substringAfter(':')
                        ?.trim()
                val answer =
                    if (sent == TestFeed.ETAG) {
                        "HTTP/1.1 304 Not Modified\r\nETag: ${TestFeed.ETAG}\r\nConnection: close\r\n\r\n"
                    } else {
                        "HTTP/1.1 200 OK\r\nContent-Type: application/rss+xml\r\nETag: ${TestFeed.ETAG}\r\n" +
                            "Content-Length: ${TestFeed.BODY.encodeToByteArray().size}\r\n" +
                            "Connection: close\r\n\r\n${TestFeed.BODY}"
                    }
                log += ServedRequest(sent, if (sent == TestFeed.ETAG) 304 else 200)
                it.getOutputStream().write(answer.encodeToByteArray())
                it.getOutputStream().flush()
            }
        }
    }
}
