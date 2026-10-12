package com.venue.companion

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.venue.companion.data.ConfigManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ConfigManagerTest {

    private lateinit var context: Context
    private lateinit var config: ConfigManager

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        config = ConfigManager(context)
        config.clearAuth()
    }

    @Test
    fun testInitialUnconfiguredState() {
        assertFalse(config.isConfigured)
        assertEquals("", config.sessionId)
        assertEquals("", config.serverId)
        assertEquals(ConfigManager.DEFAULT_MAJOR, config.major)
        assertEquals(ConfigManager.DEFAULT_MINOR, config.minor)
        assertEquals(ConfigManager.FIXED_UUID, config.uuid)
        assertEquals("未执行", config.lastOperationResult)
        assertEquals("暂无", config.lastOperationTime)
        assertFalse(config.lastOperationSuccess)
    }

    @Test
    fun testSaveAndRetrieveCredentials() {
        config.saveAuth("session_token_abc_123", "server_token_xyz_789")
        assertTrue(config.isConfigured)
        assertEquals("session_token_abc_123", config.sessionId)
        assertEquals("server_token_xyz_789", config.serverId)
    }

    @Test
    fun testClearAuthRemovesSensitiveData() {
        config.saveAuth("sensitive_token_to_clear", "server_id_to_clear")
        assertTrue(config.isConfigured)

        config.clearAuth()
        assertFalse(config.isConfigured)
        assertEquals("", config.sessionId)
        assertEquals("", config.serverId)
        assertEquals("未执行", config.lastOperationResult)
        assertEquals("暂无", config.lastOperationTime)
        assertFalse(config.lastOperationSuccess)
    }

    @Test
    fun testResetDefaultsClearsEverythingWithoutRestoringIdentity() {
        config.saveAuth("some_user_token", "some_server_id")
        config.recordOperation("到馆验证成功", true)
        assertTrue(config.isConfigured)

        config.resetDefaults()
        assertFalse(config.isConfigured)
        assertEquals("", config.sessionId)
        assertEquals("", config.serverId)
        assertEquals("未执行", config.lastOperationResult)
        assertEquals("暂无", config.lastOperationTime)
        assertFalse(config.lastOperationSuccess)
    }

    @Test
    fun testRecordOperationUpdatesTimestampAndResult() {
        config.recordOperation("到馆验证成功", true)
        assertEquals("到馆验证成功", config.lastOperationResult)
        assertTrue(config.lastOperationSuccess)
        assertTrue(config.lastOperationTime.contains(":"))
    }
}