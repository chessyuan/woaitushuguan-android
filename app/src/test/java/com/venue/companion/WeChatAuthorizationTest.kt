package com.venue.companion

import com.venue.companion.network.WeChatAuthorization
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class WeChatAuthorizationTest {
    @Test fun parsesOfficialOAuthCallback() {
        val cb = WeChatAuthorization.parseCallback(
            "https://wechat.v2.traceint.com/index.php/graphql?code=abcDEF_9876&state=1"
        )
        assertNotNull(cb)
        assertEquals("abcDEF_9876", cb!!.code)
        assertEquals("1", cb.state)
    }

    @Test fun rejectsUntrustedCallbackHost() {
        assertNull(WeChatAuthorization.parseCallback(
            "https://untrusted.example/redirect?code=abcDEF1234&state=1"
        ))
    }

    @Test fun rejectsBadCodeAndNewlines() {
        assertNull(WeChatAuthorization.parseCallback(
            "https://wechat.v2.traceint.com/callback?code=hello%0D%0Aworld"
        ))
    }

    @Test fun extractsSessionAndServerFromSetCookieCaseInsensitive() {
        val headers: Map<String?, List<String>> = mapOf(
            "set-cookie" to listOf("wechatSESS_ID=abcDEF_123456; HttpOnly; Secure"),
            "Set-Cookie" to listOf("SERVERID=server_12|34|56; Path=/")
        )
        assertEquals("abcDEF_123456", WeChatAuthorization.readCookie(headers, "wechatSESS_ID"))
        assertEquals("server_12|34|56", WeChatAuthorization.readCookie(headers, "SERVERID"))
    }

    @Test fun rejectsHeaderInjectionCookie() {
        val headers: Map<String?, List<String>> = mapOf("Set-Cookie" to listOf("wechatSESS_ID=bad%0D%0Ainject; Path=/"))
        assertNull(WeChatAuthorization.readCookie(headers, "wechatSESS_ID"))
    }
}
