package com.venue.companion

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.venue.companion.data.AuthorizationInputParser
import com.venue.companion.data.ConfigManager
import com.venue.companion.data.ParsedAuthInput
import com.venue.companion.data.SessionCredentials
import com.venue.companion.network.CheckAuthResult
import com.venue.companion.network.DefaultHttpTransport
import com.venue.companion.network.DualExchangeResult
import com.venue.companion.network.HttpResponse
import com.venue.companion.network.HttpTransport
import com.venue.companion.network.ResultType
import com.venue.companion.network.SecondStageResult
import com.venue.companion.network.VenueEngine
import com.venue.companion.network.WeChatAuthorization
import com.venue.companion.ui.AuthUiState
import com.venue.companion.ui.MainViewModel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLooper
import java.net.SocketTimeoutException

@RunWith(RobolectricTestRunner::class)
class WeChatAuthorizationTest {

    private class MockTestTransport : HttpTransport {
        var getHandler: ((url: String, headers: Map<String, String>, followRedirects: Boolean) -> HttpResponse)? = null
        var postHandler: ((url: String, body: String, headers: Map<String, String>, followRedirects: Boolean) -> HttpResponse)? = null

        override fun get(url: String, headers: Map<String, String>, followRedirects: Boolean): HttpResponse {
            return getHandler?.invoke(url, headers, followRedirects)
                ?: HttpResponse(200, "1728748800", emptyMap())
        }

        override fun post(url: String, body: String, headers: Map<String, String>, followRedirects: Boolean): HttpResponse {
            return postHandler?.invoke(url, body, headers, followRedirects)
                ?: HttpResponse(200, """{"code":0,"msg":"ok"}""", emptyMap())
        }
    }

    private lateinit var mockTransport: MockTestTransport
    private lateinit var context: Context
    private lateinit var config: ConfigManager

    @Before
    fun setup() {
        mockTransport = MockTestTransport()
        VenueEngine.transport = mockTransport
        context = ApplicationProvider.getApplicationContext()
        config = ConfigManager(context)
        config.clearAuth()
    }

    @After
    fun tearDown() {
        VenueEngine.transport = DefaultHttpTransport()
        config.clearAuth()
    }

    @Test
    fun testOfficialOAuthCallbackWithCodeAndState() {
        val input = "https://wechat.v2.traceint.com/index.php/graphql?operationName=index&code=mock_code_official_1234&state=1"
        val parsed = AuthorizationInputParser.parse(input)
        assertTrue(parsed is ParsedAuthInput.WeChatCallback)
        val cb = parsed as ParsedAuthInput.WeChatCallback
        assertEquals("mock_code_official_1234", cb.code)
        assertEquals("1", cb.state)
        assertEquals("wechat.v2.traceint.com", cb.host)
    }

    @Test
    fun testCallbackWithAdditionalQueryParams() {
        val input = "https://wechat.v2.traceint.com/index.php/graphql?operationName=index&query=query%7BuserAuth%7D&code=mock_code_extra_params&state=custom_state&from=groupmessage&isappinstalled=0"
        val parsed = AuthorizationInputParser.parse(input)
        assertTrue(parsed is ParsedAuthInput.WeChatCallback)
        val cb = parsed as ParsedAuthInput.WeChatCallback
        assertEquals("mock_code_extra_params", cb.code)
        assertEquals("custom_state", cb.state)
    }

    @Test
    fun testWeChatPastedWithSurroundingTextAndNewlines() {
        val input = """
            【微信网页版链接】
            https://wechat.v2.traceint.com/index.php/graphql?operationName=index&code=mock_code_newlines_789&state=1
            复制自公众号选座页面
        """.trimIndent()
        val parsed = AuthorizationInputParser.parse(input)
        assertTrue(parsed is ParsedAuthInput.WeChatCallback)
        val cb = parsed as ParsedAuthInput.WeChatCallback
        assertEquals("mock_code_newlines_789", cb.code)
        assertEquals("1", cb.state)
    }

    @Test
    fun testWeChatPastedWithHtmlEntityAmp() {
        val input = "https://wechat.v2.traceint.com/index.php/graphql?operationName=index&amp;code=mock_code_amp_entities&amp;state=2"
        val parsed = AuthorizationInputParser.parse(input)
        assertTrue(parsed is ParsedAuthInput.WeChatCallback)
        val cb = parsed as ParsedAuthInput.WeChatCallback
        assertEquals("mock_code_amp_entities", cb.code)
        assertEquals("2", cb.state)
    }

    @Test
    fun testWeChatUrlMissingCodeReturnsSpecificHelpMessage() {
        val input = "https://wechat.v2.traceint.com/index.php/graphql?operationName=index&state=1"
        val parsed = AuthorizationInputParser.parse(input)
        assertTrue(parsed is ParsedAuthInput.Invalid)
        val inv = parsed as ParsedAuthInput.Invalid
        assertTrue(inv.isWeChatUrlWithoutCode)
        assertEquals("未找到微信授权 code，请复制授权页面的完整链接", inv.userFriendlyReason)
        assertFalse(inv.userFriendlyReason.contains("未能识别有效授权凭证"))
    }

    @Test
    fun testUntrustedDomainRejectedWithSecurityMessage() {
        val input = "https://untrusted-phishing.site/oauth/callback?code=mock_code_evil&state=1"
        val parsed = AuthorizationInputParser.parse(input)
        assertTrue(parsed is ParsedAuthInput.Invalid)
        val inv = parsed as ParsedAuthInput.Invalid
        assertTrue(inv.userFriendlyReason.contains("安全保护：不支持向未经信任的第三方域名"))
    }

    @Test
    fun testQrEntranceUrlDetectedWithGuidanceMessage() {
        val input = "https://open.weixin.qq.com/connect/oauth2/authorize?appid=wx2996d437cd442527&redirect_uri=https%3A//wechat.v2.traceint.com/index.php/graphql&response_type=code&scope=snsapi_userinfo"
        val parsed = AuthorizationInputParser.parse(input)
        assertTrue(parsed is ParsedAuthInput.Invalid)
        val inv = parsed as ParsedAuthInput.Invalid
        assertTrue(inv.isQrEntryUrl)
        assertTrue(inv.userFriendlyReason.contains("您复制的是授权入口二维码链接"))
    }

    @Test
    fun testMockDualExchangeFirstScanSuccess() = runBlocking {
        mockTransport.getHandler = { url, _, _ ->
            if (url.contains("wxApp/wechatAuth.html")) {
                HttpResponse(
                    statusCode = 302,
                    body = "",
                    headers = mapOf("Set-Cookie" to listOf("wechatSESS_ID=mock_sess_success_111; path=/", "SERVERID=srv_1|2|3; path=/"))
                )
            } else if (url.contains("urlNew/auth.html")) {
                HttpResponse(
                    statusCode = 302,
                    body = "",
                    headers = mapOf("Set-Cookie" to listOf("Authorization=mock_jwt_abc; path=/"))
                )
            } else {
                HttpResponse(200, "", emptyMap())
            }
        }

        val res = WeChatAuthorization.exchangeDual("mock_code_dual_success", "1", mockTransport)
        assertTrue(res is DualExchangeResult.Success)
        val s = res as DualExchangeResult.Success
        assertEquals("mock_sess_success_111", s.wechatSessId)
        assertEquals("srv_1|2|3", s.serverId)
        assertEquals("mock_jwt_abc", s.authorization)
    }

    @Test
    fun testMockDualExchangeRequiresSecondLink() = runBlocking {
        mockTransport.getHandler = { url, _, _ ->
            if (url.contains("urlNew/auth.html")) {
                HttpResponse(
                    statusCode = 302,
                    body = "",
                    headers = mapOf("Set-Cookie" to listOf("Authorization=mock_jwt_first_stage_only; path=/", "SERVERID=srv_auth_only; path=/"))
                )
            } else if (url.contains("wxApp/wechatAuth.html")) {
                HttpResponse(
                    statusCode = 200,
                    body = "<html><body>微信授权失败，code been used</body></html>",
                    headers = emptyMap()
                )
            } else {
                HttpResponse(200, "", emptyMap())
            }
        }

        val res = WeChatAuthorization.exchangeDual("mock_code_race_lost", "1", mockTransport)
        assertTrue(res is DualExchangeResult.RequiresSecondLink)
        val req = res as DualExchangeResult.RequiresSecondLink
        assertEquals("mock_code_race_lost", req.pendingCode)
        assertEquals("mock_jwt_first_stage_only", req.authorization)
    }

    @Test
    fun testMockSecondStageExchangeSuccess() = runBlocking {
        mockTransport.getHandler = { url, _, _ ->
            if (url.contains("wxApp/wechatAuth.html")) {
                HttpResponse(
                    statusCode = 302,
                    body = "",
                    headers = mapOf("Set-Cookie" to listOf("wechatSESS_ID=mock_sess_stage2_ok; path=/", "SERVERID=srv_stage2|99; path=/"))
                )
            } else {
                HttpResponse(200, "", emptyMap())
            }
        }

        val res = WeChatAuthorization.exchangeSecondLink("mock_code_stage2_fresh", "1", "mock_code_stage1_old", mockTransport)
        assertTrue(res is SecondStageResult.Success)
        val s = res as SecondStageResult.Success
        assertEquals("mock_sess_stage2_ok", s.wechatSessId)
        assertEquals("srv_stage2|99", s.serverId)
    }

    @Test
    fun testMockSecondStageRejectsSameCode() = runBlocking {
        var networkHit = false
        mockTransport.getHandler = { _, _, _ ->
            networkHit = true
            HttpResponse(200, "", emptyMap())
        }

        val res = WeChatAuthorization.exchangeSecondLink("mock_same_code_123", "1", "mock_same_code_123", mockTransport)
        assertTrue(res is SecondStageResult.SameCodeRejected)
        assertFalse(networkHit) // Must not hit network
    }

    @Test
    fun testMockServerErrorHtmlDetectedAsFailure() = runBlocking {
        mockTransport.getHandler = { _, _, _ ->
            HttpResponse(
                statusCode = 200,
                body = "<html><body><h3>授权错误</h3><p>code been used</p></body></html>",
                headers = mapOf("Set-Cookie" to listOf("wechatSESS_ID=invalid_temp; path=/"))
            )
        }

        val res = WeChatAuthorization.exchangeDual("mock_code_expired", "1", mockTransport)
        assertTrue(res is DualExchangeResult.Failed)
        val f = res as DualExchangeResult.Failed
        assertTrue(f.isCodeUsedOrExpired)
        assertTrue(f.message.contains("已过期") || f.message.contains("已被使用"))
    }

    @Test
    fun testSetCookieWithWechatSessIdAndServerIdWithPipes() {
        val headers: Map<String?, List<String>> = mapOf(
            "set-cookie" to listOf("wechatSESS_ID=sess_val_valid_456; HttpOnly; Secure"),
            "Set-Cookie" to listOf("SERVERID=nginx_backend_01|pod_443:8080; Path=/")
        )
        assertEquals("sess_val_valid_456", WeChatAuthorization.readCookie(headers, "wechatSESS_ID"))
        assertEquals("nginx_backend_01|pod_443:8080", WeChatAuthorization.readCookie(headers, "SERVERID"))
    }

    @Test
    fun testSessionCredentialsModelIntegrity() {
        // Direct token
        val c1 = SessionCredentials.fromRaw("token_clean_12345678")
        assertEquals("token_clean_12345678", c1.wechatSessId)
        assertEquals("wechatSESS_ID=token_clean_12345678", c1.toCookieHeader())
        assertEquals("token_clean_12345678", c1.rawToken)

        // Cookie string with wechatSESS_ID and SERVERID
        val c2 = SessionCredentials.fromRaw("wechatSESS_ID=token_clean_12345678; SERVERID=srv_1|2|3")
        assertEquals("token_clean_12345678", c2.wechatSessId)
        assertEquals("srv_1|2|3", c2.serverId)
        assertEquals("wechatSESS_ID=token_clean_12345678; SERVERID=srv_1|2|3", c2.toCookieHeader())

        // Redundant wechatSESS_ID prefix unwrap
        val c3 = SessionCredentials.fromRaw("wechatSESS_ID=wechatSESS_ID=token_nested_12345678")
        assertEquals("token_nested_12345678", c3.wechatSessId)
        assertEquals("wechatSESS_ID=token_nested_12345678", c3.toCookieHeader())

        // URL t= parameter
        val c4 = SessionCredentials.fromRaw("https://wechat.v2.traceint.com/index.php?t=token_url_12345678&code=0")
        assertEquals("token_url_12345678", c4.wechatSessId)
    }

    @Test
    fun testViewModelWeChatUrlNeverTriggersLegacyInvalidAuthMessage() = runBlocking {
        val vm = MainViewModel(config)
        val validOAuthUrl = "https://wechat.v2.traceint.com/index.php/graphql?operationName=index&code=mock_code_vm_test&state=1"

        mockTransport.getHandler = { url, _, _ ->
            if (url.contains("wxApp/wechatAuth.html")) {
                HttpResponse(302, "", mapOf("Set-Cookie" to listOf("wechatSESS_ID=sess_vm_success; path=/")))
            } else {
                HttpResponse(302, "", mapOf("Set-Cookie" to listOf("Authorization=jwt_vm_success; path=/")))
            }
        }
        mockTransport.postHandler = { _, _, _, _ ->
            HttpResponse(200, """{"code":0,"msg":"ok"}""", emptyMap())
        }

        val result = vm.saveAuth(validOAuthUrl)
        assertTrue(result.isValid)
        assertTrue(result.isWeChatOAuthCallback)
        assertNull(result.errorMessage)
    }

    @Test
    fun testViewModelTwoStageWorkflowTransition() = runBlocking {
        val vm = MainViewModel(config)
        val url1 = "https://wechat.v2.traceint.com/index.php/graphql?code=code_first_stage&state=1"

        // Stage 1: auth.html succeeds, wechatAuth.html code used
        mockTransport.getHandler = { url, _, _ ->
            if (url.contains("urlNew/auth.html")) {
                HttpResponse(302, "", mapOf("Set-Cookie" to listOf("Authorization=jwt_stage1; path=/")))
            } else {
                HttpResponse(200, "<html><body>微信授权失败，code been used</body></html>", emptyMap())
            }
        }

        val r1 = vm.saveAuth(url1)
        assertTrue(r1.isValid)
        assertTrue(r1.isWeChatOAuthCallback)

        // Wait for coroutine to complete
        for (i in 0..50) {
            ShadowLooper.idleMainLooper()
            if (vm.uiState.value.authState == AuthUiState.AWAITING_SECOND_LINK) break
            Thread.sleep(40)
        }
        assertEquals(AuthUiState.AWAITING_SECOND_LINK, vm.uiState.value.authState)
        assertTrue(vm.uiState.value.awaitingSecondLink)
        assertEquals("code_first_stage", vm.uiState.value.pendingCode)

        // User mistakenly pastes the same code again
        val rSame = vm.saveAuth(url1)
        assertFalse(rSame.isValid)
        assertTrue(rSame.errorMessage?.contains("不能重复使用旧链接") == true)
        assertEquals(AuthUiState.AWAITING_SECOND_LINK, vm.uiState.value.authState)

        // User pastes fresh second code
        val url2 = "https://wechat.v2.traceint.com/index.php/graphql?code=code_second_stage_fresh&state=1"
        mockTransport.getHandler = { url, _, _ ->
            if (url.contains("wxApp/wechatAuth.html")) {
                HttpResponse(302, "", mapOf("Set-Cookie" to listOf("wechatSESS_ID=sess_stage2_final; path=/", "SERVERID=srv_final|1; path=/")))
            } else {
                HttpResponse(200, "", emptyMap())
            }
        }
        mockTransport.postHandler = { _, _, _, _ ->
            HttpResponse(200, """{"code":0,"msg":"ok"}""", emptyMap())
        }

        val r2 = vm.saveAuth(url2)
        assertTrue(r2.isValid)

        for (i in 0..50) {
            ShadowLooper.idleMainLooper()
            if (vm.uiState.value.authState == AuthUiState.VALID) break
            Thread.sleep(40)
        }
        assertEquals(AuthUiState.VALID, vm.uiState.value.authState)
        assertTrue(vm.uiState.value.isConfigured)
        assertNull(vm.uiState.value.pendingCode)
        assertEquals("sess_stage2_final", config.sessionId)
    }

    @Test
    fun testRecreatingViewModelRestoresConfiguredState() {
        config.saveAuth("token_persisted_12345", "server_persisted_999")
        config.recordOperation("到馆验证成功", true)

        val vmRestored = MainViewModel(config)
        assertTrue(vmRestored.uiState.value.isConfigured)
        assertEquals(AuthUiState.VALID, vmRestored.uiState.value.authState)
        assertEquals("token_persisted_12345", config.sessionId)
    }
}