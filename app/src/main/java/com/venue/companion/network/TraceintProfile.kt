package com.venue.companion.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class WatermarkIdentity(val studentNo: String?, val nickname: String?) {
    val label: String get() = studentNo ?: nickname ?: DEFAULT_LABEL

    companion object {
        const val DEFAULT_LABEL = "我爱图书馆"

        fun verified(studentNo: String?, nickname: String?): WatermarkIdentity? {
            val no = studentNo?.trim()?.takeIf { it.length in 5..32 &&
                    it.all { ch -> ch.isLetterOrDigit() || ch == '_' || ch == '-' } }
            val nick = nickname?.trim()?.filter { !it.isISOControl() }
                ?.take(24)?.takeIf { it.isNotBlank() }
            return if (no == null && nick == null) null else WatermarkIdentity(no, nick)
        }

        fun parse(body: String): WatermarkIdentity? {
            val currentUser = JSONObject(body).optJSONObject("data")
                ?.optJSONObject("userAuth")?.optJSONObject("currentUser") ?: return null
            return verified(
                currentUser.optString("user_student_no").takeUnless { it.isBlank() || it == "null" },
                currentUser.optString("user_nick").takeUnless { it.isBlank() || it == "null" }
            )
        }
    }
}

/** Authenticated same-origin account lookup; failures never affect successful seat access. */
object TraceintProfile {
    private const val URL = "https://wechat.v2.traceint.com/index.php/graphql/"
    private const val QUERY = "query index { userAuth { currentUser { user_student_no user_nick } } }"

    suspend fun fetch(
        authorization: String,
        serverId: String?,
        transport: HttpTransport = VenueEngine.transport
    ): WatermarkIdentity? = withContext(Dispatchers.IO) {
        val token = authorization.trim()
        if (token.length !in 16..4096 || !token.matches(Regex("[A-Za-z0-9._=-]+"))) {
            return@withContext null
        }
        val safeServerId = serverId?.takeIf {
            it.length in 1..256 && it.matches(Regex("[a-zA-Z0-9_.|:=-]+"))
        }
        val headers = VenueEngine.commonHeaders().toMutableMap().apply {
            put("Cookie", "Authorization=$token" +
                    (safeServerId?.let { "; SERVERID=$it" } ?: ""))
            put("Accept", "*/*")
            put("Content-Type", "application/json")
            put("App-Version", "2.2.5")
            put("Origin", "https://web.traceint.com")
            put("Referer", "https://servicewechat.com/wx3b9352e6b254ed2b/25/page-frame.html")
        }
        val body = JSONObject()
            .put("operationName", "index")
            .put("variables", JSONObject().put("pos", "App-首页").put("param", JSONArray()))
            .put("query", QUERY).toString()
        try {
            val response = transport.post(URL, body, headers, followRedirects = false)
            if (response.statusCode !in 200..299) null
            else WatermarkIdentity.parse(response.body)
        } catch (_: Exception) {
            null // No credential, URL, student ID or nickname is logged.
        }
    }
}
