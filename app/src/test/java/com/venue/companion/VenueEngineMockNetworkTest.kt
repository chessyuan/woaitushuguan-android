package com.venue.companion

import com.venue.companion.network.CheckAuthResult
import com.venue.companion.network.HttpResponse
import com.venue.companion.network.HttpTransport
import com.venue.companion.network.OperationResult
import com.venue.companion.network.ResultType
import com.venue.companion.network.VenueEngine
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.net.SocketTimeoutException
import java.net.UnknownHostException

@RunWith(RobolectricTestRunner::class)
class VenueEngineMockNetworkTest {

    private class MockTransport : HttpTransport {
        var getHandler: ((url: String, headers: Map<String, String>) -> HttpResponse)? = null
        var postHandler: ((url: String, body: String, headers: Map<String, String>) -> HttpResponse)? = null

        override fun get(url: String, headers: Map<String, String>, followRedirects: Boolean): HttpResponse {
            return getHandler?.invoke(url, headers)
                ?: HttpResponse(200, "1728748800", emptyMap())
        }

        override fun post(url: String, body: String, headers: Map<String, String>, followRedirects: Boolean): HttpResponse {
            return postHandler?.invoke(url, body, headers)
                ?: HttpResponse(200, """{"code":0,"msg":"扫码成功"}""", emptyMap())
        }
    }

    private lateinit var mockTransport: MockTransport

    @Before
    fun setup() {
        mockTransport = MockTransport()
        VenueEngine.transport = mockTransport
    }

    @After
    fun tearDown() {
        VenueEngine.transport = com.venue.companion.network.DefaultHttpTransport()
    }

    @Test
    fun testRsaTimestampEncryption() {
        val encrypted = VenueEngine.encryptTimestamp("1728748800")
        assertNotNull(encrypted)
        assertTrue(encrypted.length > 100)
    }

    @Test
    fun testMaskCredentialSafety() {
        assertEquals("****", VenueEngine.maskCredential(""))
        assertEquals("****", VenueEngine.maskCredential("12345678"))
        assertEquals("abcd****wxyz", VenueEngine.maskCredential("abcdefghijklmnopqrstuvwxyz"))
    }

    @Test
    fun testEmptySessionReturnsAuthExpired() = runBlocking {
        val res = VenueEngine.performVenueCheckIn("", 10, 7)
        assertFalse(res.success)
        assertEquals(ResultType.AUTH_EXPIRED, res.type)
        assertTrue(res.isAuthExpired)
        assertEquals("未配置有效授权凭证", res.message)

        val checkRes = VenueEngine.checkAuth("", "")
        assertFalse(checkRes.success)
        assertEquals(ResultType.AUTH_EXPIRED, checkRes.type)
        assertTrue(checkRes.isAuthExpired)
        assertEquals("未配置授权凭证", checkRes.message)
    }

    @Test
    fun testMockSuccessfulCheckIn() = runBlocking {
        mockTransport.getHandler = { _, _ -> HttpResponse(200, "1728748800", emptyMap()) }
        mockTransport.postHandler = { _, _, _ ->
            HttpResponse(200, """{"code":0,"msg":"扫码成功"}""", emptyMap())
        }

        val res = VenueEngine.performVenueCheckIn("valid_token_12345678", 10, 7)
        assertTrue(res.success)
        assertEquals(ResultType.SUCCESS, res.type)
        assertEquals("到馆验证成功", res.message)
    }

    @Test
    fun testMockCheckInNoSeatSelected() = runBlocking {
        mockTransport.getHandler = { _, _ -> HttpResponse(200, "1728748800", emptyMap()) }
        mockTransport.postHandler = { _, _, _ ->
            HttpResponse(200, """{"code":-1,"msg":"没有选座"}""", emptyMap())
        }

        val res = VenueEngine.performVenueCheckIn("valid_token_12345678", 10, 7)
        assertFalse(res.success)
        assertEquals(ResultType.FAILURE, res.type)
        assertEquals("未找到有效选座，请先在官方渠道完成选座", res.message)
    }

    @Test
    fun testMockCheckInAuthExpired() = runBlocking {
        mockTransport.getHandler = { _, _ -> HttpResponse(200, "1728748800", emptyMap()) }
        mockTransport.postHandler = { _, _, _ ->
            HttpResponse(200, """{"code":-1,"msg":"session过期"}""", emptyMap())
        }

        val res = VenueEngine.performVenueCheckIn("expired_token_12345678", 10, 7)
        assertFalse(res.success)
        assertEquals(ResultType.AUTH_EXPIRED, res.type)
        assertTrue(res.isAuthExpired)
        assertEquals("个人授权可能已失效，请重新导入", res.message)
    }

    @Test
    fun testMockCheckInHttp500ServerError() = runBlocking {
        mockTransport.getHandler = { _, _ -> HttpResponse(200, "1728748800", emptyMap()) }
        mockTransport.postHandler = { _, _, _ ->
            HttpResponse(500, "Internal Server Error", emptyMap())
        }

        val res = VenueEngine.performVenueCheckIn("valid_token_12345678", 10, 7)
        assertFalse(res.success)
        assertEquals(ResultType.NETWORK_ERROR, res.type)
        assertTrue(res.isNetworkError)
        assertTrue(res.message.contains("500"))
    }

    @Test
    fun testMockCheckInMalformedJson() = runBlocking {
        mockTransport.getHandler = { _, _ -> HttpResponse(200, "1728748800", emptyMap()) }
        mockTransport.postHandler = { _, _, _ ->
            HttpResponse(200, "Not a JSON response <html>Gateway Error</html>", emptyMap())
        }

        val res = VenueEngine.performVenueCheckIn("valid_token_12345678", 10, 7)
        assertFalse(res.success)
        assertEquals(ResultType.UNKNOWN, res.type)
        assertEquals("服务端响应格式无法识别", res.message)
    }

    @Test
    fun testMockCheckInTimeout() = runBlocking {
        mockTransport.getHandler = { _, _ -> throw SocketTimeoutException("Read timed out") }

        val res = VenueEngine.performVenueCheckIn("valid_token_12345678", 10, 7)
        assertFalse(res.success)
        assertEquals(ResultType.NETWORK_ERROR, res.type)
        assertTrue(res.isNetworkError)
        assertEquals("网络连接超时，请重试", res.message)
    }

    @Test
    fun testMockCheckInHostUnreachable() = runBlocking {
        mockTransport.getHandler = { _, _ -> throw UnknownHostException("Host unreachable") }

        val res = VenueEngine.performVenueCheckIn("valid_token_12345678", 10, 7)
        assertFalse(res.success)
        assertEquals(ResultType.NETWORK_ERROR, res.type)
        assertTrue(res.isNetworkError)
        assertEquals("网络不可达，请检查网络连接", res.message)
    }

    @Test
    fun testMockCheckAuthSuccessAndCookieExtraction() = runBlocking {
        mockTransport.postHandler = { _, _, _ ->
            HttpResponse(
                statusCode = 200,
                body = """{"code":0,"msg":"ok"}""",
                headers = mapOf("Set-Cookie" to listOf("SERVERID=srv_updated_999; path=/"))
            )
        }

        val res = VenueEngine.checkAuth("valid_sess_123", "srv_old_111")
        assertTrue(res.success)
        assertEquals(ResultType.SUCCESS, res.type)
        assertEquals("授权状态有效", res.message)
        assertEquals("srv_updated_999", res.newServerId)
    }

    @Test
    fun testMockDiagnostic() = runBlocking {
        mockTransport.getHandler = { _, _ -> HttpResponse(200, "1728748800", emptyMap()) }
        val diag = VenueEngine.runDiagnostic()
        assertTrue(diag.contains("连通正常"))
    }
}