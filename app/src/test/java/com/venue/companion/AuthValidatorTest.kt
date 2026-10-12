package com.venue.companion

import com.venue.companion.data.AuthValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthValidatorTest {

    @Test
    fun testEmptyInput() {
        val r1 = AuthValidator.parseAndValidate("")
        assertFalse(r1.isValid)
        assertEquals("输入内容不能为空", r1.errorMessage)

        val r2 = AuthValidator.parseAndValidate("   ")
        assertFalse(r2.isValid)
        assertEquals("输入内容不能为空", r2.errorMessage)

        val r3 = AuthValidator.parseAndValidate(null)
        assertFalse(r3.isValid)
        assertEquals("输入内容不能为空", r3.errorMessage)
    }

    @Test
    fun testCrlfInjectionRejection() {
        val r1 = AuthValidator.parseAndValidate("wechatSESS_ID=abc\r\nSet-Cookie: evil=1")
        assertFalse(r1.isValid)
        assertEquals("输入内容包含非法换行字符", r1.errorMessage)

        val r2 = AuthValidator.parseAndValidate("wechatSESS_ID=abc\nevil")
        assertFalse(r2.isValid)
        assertEquals("输入内容包含非法换行字符", r2.errorMessage)
    }

    @Test
    fun testOversizedInput() {
        val huge = "a".repeat(4097)
        val r = AuthValidator.parseAndValidate(huge)
        assertFalse(r.isValid)
        assertEquals("输入内容超出最大长度限制", r.errorMessage)
    }

    @Test
    fun testCookieFormatExtraction() {
        val input = "wechatSESS_ID=11223344556677889900aabbccddeeff; SERVERID=server_srv_12345|123|456"
        val r = AuthValidator.parseAndValidate(input)
        assertTrue(r.isValid)
        assertEquals("11223344556677889900aabbccddeeff", r.sessionId)
        assertEquals("server_srv_12345|123|456", r.serverId)
        assertNull(r.errorMessage)
    }

    @Test
    fun testUrlParameterExtraction() {
        val url = "https://wechat.v2.traceint.com/index.php/wxApp/devices.html?t=11223344556677889900aabbccddeeff&code=0"
        val r = AuthValidator.parseAndValidate(url)
        assertTrue(r.isValid)
        assertEquals("11223344556677889900aabbccddeeff", r.sessionId)
        assertEquals("", r.serverId)
        assertNull(r.errorMessage)
    }

    @Test
    fun testDirectTokenExtraction() {
        val token = "11223344556677889900aabbccddeeff"
        val r = AuthValidator.parseAndValidate(token)
        assertTrue(r.isValid)
        assertEquals(token, r.sessionId)
        assertEquals("", r.serverId)
        assertNull(r.errorMessage)
    }

    @Test
    fun testIllegalCharactersInToken() {
        val token = "token_with_invalid_char!@#$%^"
        val r = AuthValidator.parseAndValidate(token)
        assertFalse(r.isValid)
    }

    @Test
    fun testTokenTooShort() {
        val token = "short123"
        val r = AuthValidator.parseAndValidate(token)
        assertFalse(r.isValid)
    }
}
