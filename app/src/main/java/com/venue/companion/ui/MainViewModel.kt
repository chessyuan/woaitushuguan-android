package com.venue.companion.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.venue.companion.data.AuthParseResult
import com.venue.companion.data.AuthValidator
import com.venue.companion.data.ConfigManager
import com.venue.companion.network.ResultType
import com.venue.companion.network.VenueEngine
import com.venue.companion.network.WeChatAuthorization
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
    CONFIGURED_PENDING,
    CHECKING,
    VALID,
    EXPIRED
}

data class MainUiState(
    val isConfigured: Boolean = false,
    val authState: AuthUiState = AuthUiState.UNCONFIGURED,
    val isPerformingCheckIn: Boolean = false,
    val isCheckingAuth: Boolean = false,
    val isDiagnosing: Boolean = false,
    val isImportingAuth: Boolean = false,
    val awaitingSecondLink: Boolean = false,
    val authImportStatus: String? = null,
    val lastOperationTime: String = "暂无",
    val lastOperationResult: String = "未执行",
    val lastResultType: ResultType = ResultType.UNKNOWN,
    val diagnosticResult: String? = null
)

class MainViewModel(private val config: ConfigManager) : ViewModel() {

    private val mutex = Mutex()

    private val _uiState = MutableStateFlow(
        MainUiState(
            isConfigured = config.isConfigured,
            authState = if (config.isConfigured) AuthUiState.CONFIGURED_PENDING else AuthUiState.UNCONFIGURED,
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
                    result.isAuthExpired -> AuthUiState.EXPIRED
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
                    authState = AuthUiState.CHECKING
                )
                val result = VenueEngine.checkAuth(config.sessionId, config.serverId)

                result.newServerId?.let { config.serverId = it }

                val nextAuthState = when {
                    result.success -> AuthUiState.VALID
                    result.isAuthExpired -> AuthUiState.EXPIRED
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

    fun saveAuth(rawInput: String): AuthParseResult {
        if (WeChatAuthorization.isOAuthCallback(rawInput)) {
            if (_uiState.value.isImportingAuth) {
                return AuthParseResult(null, null, false, "正在处理上一条授权链接，请稍候")
            }
            if (WeChatAuthorization.parseCallback(rawInput) == null) {
                return AuthParseResult(null, null, false, "请复制微信官方授权页面的完整链接")
            }
            _uiState.value = _uiState.value.copy(
                isImportingAuth = true, awaitingSecondLink = false,
                authImportStatus = "正在兑换微信授权，请不要重复提交同一条链接…"
            )
            viewModelScope.launch {
                if (!mutex.tryLock()) {
                    _uiState.value = _uiState.value.copy(
                        isImportingAuth = false, authImportStatus = "其他操作正在进行，请稍后重新扫码"
                    )
                    return@launch
                }
                try {
                    val exchanged = WeChatAuthorization.exchange(rawInput)
                    if (exchanged.sessionId == null) {
                        _uiState.value = _uiState.value.copy(
                            isImportingAuth = false, awaitingSecondLink = exchanged.needsFreshLink,
                            authImportStatus = exchanged.message
                        )
                        return@launch
                    }
                    val checked = VenueEngine.checkAuth(exchanged.sessionId, exchanged.serverId)
                    if (!checked.success) {
                        _uiState.value = _uiState.value.copy(
                            isImportingAuth = false, awaitingSecondLink = true,
                            authImportStatus = if (checked.isNetworkError)
                                "会话已获取，但网络核验失败，请检查网络后重新扫码"
                            else "本次会话核验未通过，请用同一个微信重新扫码、粘贴新链接"
                        )
                        return@launch
                    }
                    try {
                        config.saveAuth(exchanged.sessionId, checked.newServerId ?: exchanged.serverId)
                        _uiState.value = _uiState.value.copy(
                            isConfigured = true, authState = AuthUiState.VALID,
                            isImportingAuth = false, awaitingSecondLink = false,
                            authImportStatus = "微信授权成功，二维码已自动隐藏"
                        )
                        _snackbarEvent.emit("微信授权成功")
                    } catch (_: Exception) {
                        _uiState.value = _uiState.value.copy(
                            isImportingAuth = false, authImportStatus = "本机安全存储不可用，授权未保存"
                        )
                    }
                } finally {
                    mutex.unlock()
                }
            }
            return AuthParseResult(null, null, true)
        }
        val result = AuthValidator.parseAndValidate(rawInput)
        if (result.isValid && !result.sessionId.isNullOrBlank()) {
            try {
                config.saveAuth(result.sessionId, result.serverId ?: "")
            } catch (_: Exception) {
                return AuthParseResult(null, null, false, "本机安全存储不可用，无法保存授权")
            }
            _uiState.value = _uiState.value.copy(
                isConfigured = true,
                authState = AuthUiState.CONFIGURED_PENDING,
                awaitingSecondLink = false,
                authImportStatus = "凭据已保存，点击检查授权状态确认有效性" 
            )
            viewModelScope.launch {
                _snackbarEvent.emit("授权配置已保存")
            }
        }
        return result
    }

    fun clearAuth() {
        try {
            config.clearAuth()
        } catch (_: Exception) {
            viewModelScope.launch { _snackbarEvent.emit("清除授权失败，请重试") }
            return
        }
        _uiState.value = _uiState.value.copy(
            isConfigured = false,
            authState = AuthUiState.UNCONFIGURED,
            awaitingSecondLink = false,
            authImportStatus = null,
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