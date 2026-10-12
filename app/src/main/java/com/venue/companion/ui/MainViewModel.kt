package com.venue.companion.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.venue.companion.data.AuthParseResult
import com.venue.companion.data.AuthorizationInputParser
import com.venue.companion.data.ConfigManager
import com.venue.companion.data.ParsedAuthInput
import com.venue.companion.data.SessionCredentials
import com.venue.companion.network.DualExchangeResult
import com.venue.companion.network.ResultType
import com.venue.companion.network.SecondStageResult
import com.venue.companion.network.VenueEngine
import com.venue.companion.network.WeChatAuthorization
import com.venue.companion.network.TraceintProfile
import com.venue.companion.network.WatermarkIdentity
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex

enum class AuthUiState {
    UNCONFIGURED,
    AWAITING_FIRST_LINK,
    PARSING,
    EXCHANGING,
    AWAITING_SECOND_LINK,
    VERIFYING,
    VALID,
    NETWORK_ERROR_PENDING,
    FAILED_OR_EXPIRED
}

data class MainUiState(
    val isConfigured: Boolean = false,
    val watermarkLabel: String = WatermarkIdentity.DEFAULT_LABEL,
    val authState: AuthUiState = AuthUiState.UNCONFIGURED,
    val pendingCode: String? = null,
    val isPerformingCheckIn: Boolean = false,
    val isCheckingAuth: Boolean = false,
    val isDiagnosing: Boolean = false,
    val isImportingAuth: Boolean = false,
    val authImportStatus: String? = null,
    val lastDiagnosticTrace: String? = null,
    val lastOperationTime: String = "暂无",
    val lastOperationResult: String = "未执行",
    val lastResultType: ResultType = ResultType.UNKNOWN,
    val diagnosticResult: String? = null
) {
    val awaitingSecondLink: Boolean
        get() = authState == AuthUiState.AWAITING_SECOND_LINK

    val isAuthExpired: Boolean
        get() = authState == AuthUiState.FAILED_OR_EXPIRED
}

class MainViewModel(private val config: ConfigManager) : ViewModel() {

    private val mutex = Mutex()
    private var pendingIdentity: WatermarkIdentity? = null

    private suspend fun updateIdentity(jwt: String?, serverId: String?) {
        val identity = jwt?.takeIf { it.isNotBlank() }?.let { TraceintProfile.fetch(it, serverId) }
        config.saveIdentity(identity)
        _uiState.value = _uiState.value.copy(watermarkLabel = config.watermarkLabel)
    }


    private val _uiState = MutableStateFlow(
        MainUiState(
            isConfigured = config.isConfigured,
            watermarkLabel = config.watermarkLabel,
            authState = if (config.isConfigured) AuthUiState.VALID else AuthUiState.UNCONFIGURED,
            lastOperationTime = config.lastOperationTime,
            lastOperationResult = config.lastOperationResult,
            lastResultType = if (config.lastOperationSuccess) ResultType.SUCCESS else ResultType.UNKNOWN
        )
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private val _snackbarEvent = MutableSharedFlow<String>()
    val snackbarEvent: SharedFlow<String> = _snackbarEvent.asSharedFlow()

    fun performCheckIn() {
        viewModelScope.launch {
            if (!mutex.tryLock()) return@launch
            try {
                if (!config.isConfigured) {
                    _snackbarEvent.emit("请先配置个人授权凭证")
                    return@launch
                }
                _uiState.value = _uiState.value.copy(isPerformingCheckIn = true)
                val result = VenueEngine.performVenueCheckIn(
                    sessionId = config.sessionId,
                    major = config.major,
                    minor = config.minor
                )
                config.recordOperation(result.message, result.success)

                val nextAuthState = when {
                    result.success -> AuthUiState.VALID
                    result.isAuthExpired -> AuthUiState.FAILED_OR_EXPIRED
                    else -> _uiState.value.authState
                }

                _uiState.value = _uiState.value.copy(
                    isPerformingCheckIn = false,
                    authState = nextAuthState,
                    lastOperationTime = config.lastOperationTime,
                    lastOperationResult = result.message,
                    lastResultType = result.type
                )
                _snackbarEvent.emit(result.message)
            } finally {
                mutex.unlock()
            }
        }
    }

    fun checkAuth() {
        viewModelScope.launch {
            if (!mutex.tryLock()) return@launch
            try {
                if (!config.isConfigured) {
                    _snackbarEvent.emit("未配置授权凭证")
                    return@launch
                }
                val prevAuthState = _uiState.value.authState
                _uiState.value = _uiState.value.copy(
                    isCheckingAuth = true,
                    authState = AuthUiState.VERIFYING
                )
                val result = VenueEngine.checkAuth(config.sessionId, config.serverId)

                result.newServerId?.let { config.serverId = it }
                result.newSessionId?.let { config.sessionId = it }

                val nextAuthState = when {
                    result.success -> AuthUiState.VALID
                    result.isAuthExpired -> AuthUiState.FAILED_OR_EXPIRED
                    result.isNetworkError -> AuthUiState.NETWORK_ERROR_PENDING
                    else -> prevAuthState
                }

                _uiState.value = _uiState.value.copy(
                    isCheckingAuth = false,
                    authState = nextAuthState
                )
                _snackbarEvent.emit(result.message)
            } finally {
                mutex.unlock()
            }
        }
    }

    fun startReauthorization() {
        pendingIdentity = null
        _uiState.value = _uiState.value.copy(
            watermarkLabel = config.watermarkLabel,
            authState = AuthUiState.AWAITING_FIRST_LINK,
            pendingCode = null,
            authImportStatus = null
        )
    }

    fun saveAuth(rawInput: String): AuthParseResult {
        if (_uiState.value.isImportingAuth) {
            return AuthParseResult(null, null, false, "正在处理授权，请稍候…")
        }

        val wasAwaitingSecondLink = _uiState.value.awaitingSecondLink && !_uiState.value.pendingCode.isNullOrBlank()
        val pendingCodeBefore = _uiState.value.pendingCode

        _uiState.value = _uiState.value.copy(
            authState = AuthUiState.PARSING,
            isImportingAuth = true
        )

        val parsed = AuthorizationInputParser.parse(rawInput)

        when (parsed) {
            is ParsedAuthInput.Invalid -> {
                val fallbackState = if (_uiState.value.awaitingSecondLink) {
                    AuthUiState.AWAITING_SECOND_LINK
                } else if (config.isConfigured) {
                    _uiState.value.authState
                } else {
                    AuthUiState.UNCONFIGURED
                }
                _uiState.value = _uiState.value.copy(
                    isImportingAuth = false,
                    authState = fallbackState,
                    authImportStatus = parsed.userFriendlyReason,
                    lastDiagnosticTrace = parsed.diagnostics
                )
                return AuthParseResult(null, null, false, parsed.userFriendlyReason, diagnostics = parsed.diagnostics)
            }

            is ParsedAuthInput.CookieCredentials, is ParsedAuthInput.RawToken -> {
                val creds = when (parsed) {
                    is ParsedAuthInput.CookieCredentials -> parsed.credentials
                    is ParsedAuthInput.RawToken -> parsed.credentials
                }

                _uiState.value = _uiState.value.copy(
                    authState = AuthUiState.VERIFYING,
                    authImportStatus = "已识别会话凭证，正在向服务端核验状态…",
                    lastDiagnosticTrace = if (parsed is ParsedAuthInput.CookieCredentials) parsed.diagnostics else (parsed as ParsedAuthInput.RawToken).diagnostics
                )

                viewModelScope.launch {
                    if (!mutex.tryLock()) {
                        _uiState.value = _uiState.value.copy(isImportingAuth = false)
                        return@launch
                    }
                    try {
                        val checked = VenueEngine.checkAuth(creds.wechatSessId, creds.serverId)
                        if (checked.success) {
                            config.saveAuth(checked.newSessionId ?: creds.wechatSessId, checked.newServerId ?: creds.serverId)
                            config.clearIdentity()
                            _uiState.value = _uiState.value.copy(
                                isConfigured = true,
                                watermarkLabel = config.watermarkLabel,
                                authState = AuthUiState.VALID,
                                isImportingAuth = false,
                                pendingCode = null,
                                authImportStatus = "授权状态有效，凭据已安全保存"
                            )
                            _snackbarEvent.emit("授权配置已保存并核验成功")
                        } else if (checked.isNetworkError) {
                            config.saveAuth(creds.wechatSessId, creds.serverId)
                            config.clearIdentity()
                            _uiState.value = _uiState.value.copy(
                                isConfigured = true,
                                watermarkLabel = config.watermarkLabel,
                                authState = AuthUiState.NETWORK_ERROR_PENDING,
                                isImportingAuth = false,
                                pendingCode = null,
                                authImportStatus = "凭据已保存，但网络核验未完成：${checked.message}。请稍后点击检查授权"
                            )
                            _snackbarEvent.emit("凭据已保存，网络核验待确认")
                        } else {
                            _uiState.value = _uiState.value.copy(
                                isImportingAuth = false,
                                authState = AuthUiState.FAILED_OR_EXPIRED,
                                authImportStatus = "凭据核验未通过：${checked.message}"
                            )
                        }
                    } finally {
                        mutex.unlock()
                    }
                }
                return AuthParseResult(creds.wechatSessId, creds.serverId, true)
            }

            is ParsedAuthInput.WeChatCallback -> {
                if (wasAwaitingSecondLink) {
                    val pending = pendingCodeBefore
                    if (parsed.code == pending) {
                        _uiState.value = _uiState.value.copy(
                            isImportingAuth = false,
                            authState = AuthUiState.AWAITING_SECOND_LINK,
                            authImportStatus = "第二步需要重新授权生成一条新链接，请重新扫码，不能重复使用旧链接！"
                        )
                        return AuthParseResult(null, null, false, "第二步需要重新授权生成一条新链接，请重新扫码，不能重复使用旧链接！")
                    }

                    _uiState.value = _uiState.value.copy(
                        authState = AuthUiState.EXCHANGING,
                        authImportStatus = "正在使用第二条新链接兑换签到会话…"
                    )

                    viewModelScope.launch {
                        if (!mutex.tryLock()) {
                            _uiState.value = _uiState.value.copy(isImportingAuth = false)
                            return@launch
                        }
                        try {
                            when (val secondRes = WeChatAuthorization.exchangeSecondLink(parsed.code, parsed.state, pending)) {
                                is SecondStageResult.Success -> {
                                    _uiState.value = _uiState.value.copy(
                                        authState = AuthUiState.VERIFYING,
                                        authImportStatus = "已获取签到会话，正在核验授权…"
                                    )
                                    val checked = VenueEngine.checkAuth(secondRes.wechatSessId, secondRes.serverId)
                                    if (checked.success) {
                                        config.saveAuth(checked.newSessionId ?: secondRes.wechatSessId, checked.newServerId ?: secondRes.serverId)
                                        config.saveIdentity(pendingIdentity)
                                        pendingIdentity = null
                                        _uiState.value = _uiState.value.copy(
                                            isConfigured = true,
                                            watermarkLabel = config.watermarkLabel,
                                            authState = AuthUiState.VALID,
                                            isImportingAuth = false,
                                            pendingCode = null,
                                            authImportStatus = "微信授权成功，二维码已自动隐藏"
                                        )
                                        _snackbarEvent.emit("微信授权成功")
                                    } else if (checked.isNetworkError) {
                                        config.saveAuth(secondRes.wechatSessId, secondRes.serverId)
                                        config.saveIdentity(pendingIdentity)
                                        pendingIdentity = null
                                        _uiState.value = _uiState.value.copy(
                                            isConfigured = true,
                                            watermarkLabel = config.watermarkLabel,
                                            authState = AuthUiState.NETWORK_ERROR_PENDING,
                                            isImportingAuth = false,
                                            pendingCode = null,
                                            authImportStatus = "会话已获取，但网络核验未完成（${checked.message}），请稍后点击检查授权"
                                        )
                                        _snackbarEvent.emit("微信授权已获取，网络核验待确认")
                                    } else {
                                        _uiState.value = _uiState.value.copy(
                                            isImportingAuth = false,
                                            authState = AuthUiState.FAILED_OR_EXPIRED,
                                            authImportStatus = "会话核验未通过：${checked.message}，请重新扫码获取新链接"
                                        )
                                    }
                                }
                                is SecondStageResult.SameCodeRejected -> {
                                    _uiState.value = _uiState.value.copy(
                                        isImportingAuth = false,
                                        authState = AuthUiState.AWAITING_SECOND_LINK,
                                        authImportStatus = secondRes.message
                                    )
                                }
                                is SecondStageResult.Failed -> {
                                    _uiState.value = _uiState.value.copy(
                                        isImportingAuth = false,
                                        authState = AuthUiState.FAILED_OR_EXPIRED,
                                        authImportStatus = secondRes.message
                                    )
                                }
                                is SecondStageResult.NetworkError -> {
                                    _uiState.value = _uiState.value.copy(
                                        isImportingAuth = false,
                                        authState = AuthUiState.NETWORK_ERROR_PENDING,
                                        authImportStatus = secondRes.message
                                    )
                                }
                            }
                        } finally {
                            mutex.unlock()
                        }
                    }
                    return AuthParseResult(null, null, true, isWeChatOAuthCallback = true, weChatCallback = parsed)
                }

                // First Stage: Dual exchange
                _uiState.value = _uiState.value.copy(
                    authState = AuthUiState.EXCHANGING,
                    authImportStatus = "正在兑换微信授权，请不要重复提交同一条链接…"
                )

                viewModelScope.launch {
                    if (!mutex.tryLock()) {
                        _uiState.value = _uiState.value.copy(isImportingAuth = false)
                        return@launch
                    }
                    try {
                        val dualRes = WeChatAuthorization.exchangeDual(parsed.code, parsed.state)
                        when (dualRes) {
                            is DualExchangeResult.Success -> {
                                _uiState.value = _uiState.value.copy(
                                    authState = AuthUiState.VERIFYING,
                                    authImportStatus = "已获取签到凭据，正在核验授权…"
                                )
                                val checked = VenueEngine.checkAuth(dualRes.wechatSessId, dualRes.serverId)
                                if (checked.success) {
                                    config.saveAuth(checked.newSessionId ?: dualRes.wechatSessId, checked.newServerId ?: dualRes.serverId)
                                    _uiState.value = _uiState.value.copy(
                                        isConfigured = true,
                                        authState = AuthUiState.VALID,
                                        isImportingAuth = false,
                                        pendingCode = null,
                                        authImportStatus = "微信授权成功，二维码已自动隐藏"
                                    )
                                    updateIdentity(dualRes.authorization, dualRes.serverId)
                                    _snackbarEvent.emit("微信授权成功")
                                } else if (checked.isNetworkError) {
                                    config.saveAuth(dualRes.wechatSessId, dualRes.serverId)
                                    _uiState.value = _uiState.value.copy(
                                        isConfigured = true,
                                        authState = AuthUiState.NETWORK_ERROR_PENDING,
                                        isImportingAuth = false,
                                        pendingCode = null,
                                        authImportStatus = "会话已获取，但网络核验未完成（${checked.message}），请稍后点击检查授权"
                                    )
                                    updateIdentity(dualRes.authorization, dualRes.serverId)
                                    _snackbarEvent.emit("微信授权已获取，网络核验待确认")
                                } else {
                                    _uiState.value = _uiState.value.copy(
                                        isImportingAuth = false,
                                        authState = AuthUiState.FAILED_OR_EXPIRED,
                                        authImportStatus = "本次会话核验未通过，请用同一个微信重新扫码、粘贴新链接"
                                    )
                                }
                            }
                                                        is DualExchangeResult.RequiresSecondLink -> {
                                pendingIdentity = dualRes.authorization?.let { TraceintProfile.fetch(it, dualRes.serverId) }
                                _uiState.value = _uiState.value.copy(
                                    isImportingAuth = false,
                                    authState = AuthUiState.AWAITING_SECOND_LINK,
                                    pendingCode = dualRes.pendingCode,
                                    authImportStatus = "第一次授权已完成，请使用同一个微信重新扫码，并粘贴第二条新链接。"
                                )
                            }
                            is DualExchangeResult.Failed -> {
                                _uiState.value = _uiState.value.copy(
                                    isImportingAuth = false,
                                    authState = AuthUiState.FAILED_OR_EXPIRED,
                                    authImportStatus = dualRes.message
                                )
                            }
                            is DualExchangeResult.NetworkError -> {
                                _uiState.value = _uiState.value.copy(
                                    isImportingAuth = false,
                                    authState = AuthUiState.NETWORK_ERROR_PENDING,
                                    authImportStatus = dualRes.message
                                )
                            }
                        }
                    } finally {
                        mutex.unlock()
                    }
                }
                return AuthParseResult(null, null, true, isWeChatOAuthCallback = true, weChatCallback = parsed)
            }
        }
    }

    fun clearAuth() {
        try {
            config.clearAuth()
            pendingIdentity = null
        } catch (_: Exception) {
            viewModelScope.launch { _snackbarEvent.emit("清除授权失败，请重试") }
            return
        }
        _uiState.value = _uiState.value.copy(
            isConfigured = false,
            watermarkLabel = config.watermarkLabel,
            authState = AuthUiState.UNCONFIGURED,
            pendingCode = null,
            authImportStatus = null,
            lastDiagnosticTrace = null,
            lastOperationTime = config.lastOperationTime,
            lastOperationResult = config.lastOperationResult,
            lastResultType = ResultType.UNKNOWN
        )
        viewModelScope.launch {
            _snackbarEvent.emit("已清除本机授权")
        }
    }

    fun runDiagnostic() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isDiagnosing = true, diagnosticResult = "正在测试网络连通性...")
            val result = VenueEngine.runDiagnostic()
            _uiState.value = _uiState.value.copy(isDiagnosing = false, diagnosticResult = result)
        }
    }
}