package com.venue.companion.data

import android.content.Context
import android.content.SharedPreferences
import com.venue.companion.security.SecurePrefs
import com.venue.companion.network.WatermarkIdentity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Public configuration manager.
 * Stores non-sensitive metadata in standard SharedPreferences and sensitive credentials in SecurePrefs.
 * Initial installation is strictly unconfigured with zero hardcoded credentials or private identities.
 */
class ConfigManager(context: Context) {
    private val securePrefs = SecurePrefs(context)
    private val prefs: SharedPreferences = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    val major: Int
        get() = DEFAULT_MAJOR

    val minor: Int
        get() = DEFAULT_MINOR

    val uuid: String
        get() = FIXED_UUID

    var sessionId: String
        get() = securePrefs.getString(KEY_SESSION_ID, "")
        set(value) = securePrefs.putString(KEY_SESSION_ID, value.trim())

    var serverId: String
        get() = securePrefs.getString(KEY_SERVER_ID, "")
        set(value) = securePrefs.putString(KEY_SERVER_ID, value.trim())

    var lastOperationTime: String
        get() = prefs.getString(KEY_LAST_OP_TIME, "暂无") ?: "暂无"
        set(value) = prefs.edit().putString(KEY_LAST_OP_TIME, value).apply()

    var lastOperationResult: String
        get() = prefs.getString(KEY_LAST_OP_RESULT, "未执行") ?: "未执行"
        set(value) = prefs.edit().putString(KEY_LAST_OP_RESULT, value).apply()

    var lastOperationSuccess: Boolean
        get() = prefs.getBoolean(KEY_LAST_OP_SUCCESS, false)
        set(value) = prefs.edit().putBoolean(KEY_LAST_OP_SUCCESS, value).apply()

    val isConfigured: Boolean
        get() = sessionId.isNotBlank()

    val watermarkLabel: String
        get() = WatermarkIdentity.verified(
            securePrefs.getString(KEY_STUDENT_NO, ""),
            securePrefs.getString(KEY_NICKNAME, "")
        )?.label ?: WatermarkIdentity.DEFAULT_LABEL

    fun saveIdentity(identity: WatermarkIdentity?) {
        securePrefs.putString(KEY_STUDENT_NO, identity?.studentNo.orEmpty())
        securePrefs.putString(KEY_NICKNAME, identity?.nickname.orEmpty())
    }

    fun clearIdentity() = saveIdentity(null)

    fun saveAuth(newSessionId: String, newServerId: String) {
        sessionId = newSessionId
        serverId = newServerId
    }

    fun clearAuth() {
        securePrefs.clear()
        lastOperationResult = "未执行"
        lastOperationTime = "暂无"
        lastOperationSuccess = false
    }

    fun resetDefaults() {
        clearAuth()
    }

    fun recordOperation(resultText: String, success: Boolean = false) {
        val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        lastOperationTime = formatter.format(Date())
        lastOperationResult = resultText
        lastOperationSuccess = success
    }

    companion object {
        private const val PREF_NAME = "venue_companion_public_config"

        const val DEFAULT_MAJOR = 10
        const val DEFAULT_MINOR = 7
        const val FIXED_UUID = "fda50693-a4e2-4fb1-afcf-c6eb07647825"

        private const val KEY_SESSION_ID = "session_id"
        private const val KEY_SERVER_ID = "server_id"
        private const val KEY_STUDENT_NO = "profile_student_no"
        private const val KEY_NICKNAME = "profile_nickname"
        private const val KEY_LAST_OP_TIME = "last_operation_time"
        private const val KEY_LAST_OP_RESULT = "last_operation_result"
        private const val KEY_LAST_OP_SUCCESS = "last_operation_success"
    }
}