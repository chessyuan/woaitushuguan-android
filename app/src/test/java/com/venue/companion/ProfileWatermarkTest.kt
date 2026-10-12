package com.venue.companion

import androidx.test.core.app.ApplicationProvider
import com.venue.companion.data.ConfigManager
import com.venue.companion.network.WatermarkIdentity
import com.venue.companion.ui.theme.ThemeManager
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ProfileWatermarkTest {
    @Test
    fun studentNumberIsPreferredOverNickname() {
        val data = """{"data":{"userAuth":{"currentUser":{"user_student_no":"STU2024999","user_nick":"小明"}}}}"""
        assertEquals("STU2024999", WatermarkIdentity.parse(data)?.label)
    }

    @Test
    fun nicknameIsUsedWhenStudentNoMissing() {
        val data = """{"data":{"userAuth":{"currentUser":{"user_student_no":"","user_nick":"匿名同学"}}}}"""
        assertEquals("匿名同学", WatermarkIdentity.parse(data)?.label)
    }

    @Test
    fun invalidIdentityFallsBackToGenericLabel() {
        val data = """{"data":{"userAuth":{"currentUser":{"user_student_no":"x","user_nick":""}}}}"""
        assertNull(WatermarkIdentity.parse(data))
        assertEquals("我爱图书馆", WatermarkIdentity.DEFAULT_LABEL)
    }

    @Test
    fun clearingAuthorizationAlsoClearsIdentity() {
        val config = ConfigManager(ApplicationProvider.getApplicationContext())
        config.clearAuth()
        config.saveAuth("synthetic_test_token", "synthetic_test_server")
        config.saveIdentity(WatermarkIdentity.verified("STU2024999", "Mock"))
        assertEquals("STU2024999", config.watermarkLabel)
        config.clearAuth()
        assertEquals("我爱图书馆", config.watermarkLabel)
    }
}
