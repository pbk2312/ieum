package com.ieum.member.config

import com.ieum.member.support.IntegrationTest
import com.sun.net.httpserver.HttpServer
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.web.client.ResourceAccessException
import org.springframework.web.client.RestClient
import java.net.InetAddress
import java.net.InetSocketAddress
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** application.yml 의 설정이 Spring 이 만드는 RestClient 에 적용되는지 실제 HTTP 로 확인한다. */
@IntegrationTest
class HttpClientSettingsTest(
    @Autowired private val builder: RestClient.Builder,
) {
    private val release = CountDownLatch(1)
    private val executor = Executors.newCachedThreadPool()
    private val server =
        HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0).apply {
            executor = this@HttpClientSettingsTest.executor
            createContext("/redirect") { exchange ->
                exchange.responseHeaders.add("Location", "/target")
                exchange.sendResponseHeaders(302, -1)
                exchange.close()
            }
            createContext("/target") { exchange ->
                exchange.sendResponseHeaders(200, -1)
                exchange.close()
            }
            createContext("/slow") { exchange ->
                release.await(10, TimeUnit.SECONDS)
                exchange.sendResponseHeaders(200, -1)
                exchange.close()
            }
            start()
        }

    @AfterEach
    fun stop() {
        release.countDown()
        server.stop(0)
        executor.shutdown()
    }

    @Test
    fun `리다이렉트를 따라가지 않는다`() {
        val response = get("/redirect")

        assertThat(response.statusCode.value()).isEqualTo(302)
    }

    @Test
    fun `응답이 읽기 제한 시간을 넘으면 실패한다`() {
        assertThrows<ResourceAccessException> { get("/slow") }
    }

    private fun get(path: String) =
        builder
            .build()
            .get()
            .uri("http://${server.address.hostString}:${server.address.port}$path")
            .retrieve()
            .toBodilessEntity()
}
