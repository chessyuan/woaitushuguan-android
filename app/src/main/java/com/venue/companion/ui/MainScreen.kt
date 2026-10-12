package com.venue.companion.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.venue.companion.R
import com.venue.companion.data.ConfigManager
import com.venue.companion.network.ResultType
import com.venue.companion.ui.background.AppTechBackgroundContainer
import com.venue.companion.ui.components.BadgeState
import com.venue.companion.ui.components.OneUiCard
import com.venue.companion.ui.components.OneUiHeader
import com.venue.companion.ui.components.OneUiPrimaryButton
import com.venue.companion.ui.components.OneUiSecondaryButton
import com.venue.companion.ui.components.OneUiStatusBadge
import com.venue.companion.ui.components.SettingsBottomSheet
import com.venue.companion.ui.design.AppSpacing
import com.venue.companion.ui.theme.LocalThemeState
import kotlinx.coroutines.flow.collectLatest

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()
    val themeState = LocalThemeState.current

    val snackbarHostState = remember { SnackbarHostState() }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var isSheetOpen by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvent.collectLatest { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    AppTechBackgroundContainer(
        isEnabled = true,
        isAnimated = themeState.isAuroraAnimated,
        watermarkText = if (themeState.isWatermarkEnabled) themeState.watermarkText else null,
        modifier = modifier.fillMaxSize()
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = AppSpacing.ScreenHorizontal)
            ) {
                // One UI Header
                OneUiHeader(
                    title = "我爱图书馆",
                    subtitle = "简洁的个人工具",
                    onSettingsClick = { isSheetOpen = true },
                    settingsIcon = painterResource(R.drawable.ic_settings)
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Core Action Card
                OneUiCard {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val currentBadge = when {
                            uiState.isPerformingCheckIn -> BadgeState.PROCESSING
                            uiState.isCheckingAuth || uiState.authState == AuthUiState.VERIFYING -> BadgeState.CHECKING
                            uiState.authState == AuthUiState.UNCONFIGURED || uiState.authState == AuthUiState.AWAITING_FIRST_LINK -> BadgeState.UNCONFIGURED
                            uiState.authState == AuthUiState.VALID -> BadgeState.VALID
                            uiState.authState == AuthUiState.FAILED_OR_EXPIRED -> BadgeState.EXPIRED
                            uiState.authState == AuthUiState.AWAITING_SECOND_LINK -> BadgeState.CONFIGURED_PENDING
                            uiState.authState == AuthUiState.NETWORK_ERROR_PENDING -> BadgeState.CONFIGURED_PENDING
                            else -> BadgeState.CONFIGURED_PENDING
                        }

                        OneUiStatusBadge(state = currentBadge)

                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = when (uiState.authState) {
                                AuthUiState.UNCONFIGURED, AuthUiState.AWAITING_FIRST_LINK ->
                                    "尚未配置个人授权。请点击下方按钮快速配置凭证。"
                                AuthUiState.VALID ->
                                    "授权状态有效。可在需要时手动点击进行单次到馆验证。"
                                AuthUiState.FAILED_OR_EXPIRED ->
                                    "个人授权已失效或过期，请点击右上角设置重新导入。"
                                AuthUiState.VERIFYING, AuthUiState.EXCHANGING, AuthUiState.PARSING ->
                                    "正在向服务端验证授权有效性，请稍候..."
                                AuthUiState.AWAITING_SECOND_LINK ->
                                    "第一步授权已完成，还差最后一步，请重新扫码并粘贴第二条新链接。"
                                AuthUiState.NETWORK_ERROR_PENDING ->
                                    "网络异常，授权状态待确认。请稍后点击检查授权状态。"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 13.sp,
                            lineHeight = 19.sp
                        )

                        Spacer(modifier = Modifier.height(20.dp))

                        // Primary Action Button
                        if (!uiState.isConfigured) {
                            OneUiPrimaryButton(
                                text = "配置个人授权",
                                onClick = { isSheetOpen = true },
                                enabled = true
                            )
                        } else {
                            OneUiPrimaryButton(
                                text = "一键到馆验证",
                                onClick = { viewModel.performCheckIn() },
                                enabled = !uiState.isCheckingAuth,
                                isLoading = uiState.isPerformingCheckIn,
                                loadingText = "正在提交到馆验证..."
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            OneUiSecondaryButton(
                                text = "检查授权状态",
                                onClick = { viewModel.checkAuth() },
                                enabled = !uiState.isPerformingCheckIn,
                                isLoading = uiState.isCheckingAuth,
                                loadingText = "正在检查..."
                            )
                        }

                        // Operation Result Card (if any execution happened)
                        if (uiState.lastOperationResult != "未执行") {
                            Spacer(modifier = Modifier.height(18.dp))
                            val (resBg, resTextColor) = when (uiState.lastResultType) {
                                ResultType.SUCCESS ->
                                    MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
                                ResultType.FAILURE ->
                                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f) to MaterialTheme.colorScheme.onErrorContainer
                                ResultType.AUTH_EXPIRED ->
                                    MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
                                ResultType.NETWORK_ERROR ->
                                    MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
                                ResultType.UNKNOWN ->
                                    MaterialTheme.colorScheme.surfaceContainerHigh to MaterialTheme.colorScheme.onSurface
                            }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = resBg,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "最近执行: ${uiState.lastOperationResult}",
                                    color = resTextColor,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Operation Timestamp
                        Text(
                            text = "操作时间：${uiState.lastOperationTime}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                            fontSize = 11.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Bottom Disclaimer Card
                Surface(
                    shape = RoundedCornerShape(AppSpacing.CardCorner),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_info),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "非官方个人辅助工具 · 仅供单次手动操作，不包含自动选座、定时任务或后台常驻服务。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }

        // Settings Sheet
        if (isSheetOpen) {
            SettingsBottomSheet(
                sheetState = sheetState,
                isConfigured = uiState.isConfigured,
                authState = uiState.authState,
                isAuthExpired = uiState.authState == AuthUiState.FAILED_OR_EXPIRED,
                isImportingAuth = uiState.isImportingAuth,
                awaitingSecondLink = uiState.awaitingSecondLink,
                authImportStatus = uiState.authImportStatus,
                onDismissRequest = { isSheetOpen = false },
                onSaveAuth = { rawInput ->
                    viewModel.saveAuth(rawInput)
                },
                onCheckAuth = { viewModel.checkAuth() },
                onClearAuth = { viewModel.clearAuth() },
                onStartReauthorize = { viewModel.startReauthorization() },
                onRunDiagnostic = { viewModel.runDiagnostic() },
                diagnosticResult = uiState.diagnosticResult,
                lastDiagnosticTrace = uiState.lastDiagnosticTrace,
                isDiagnosing = uiState.isDiagnosing,
                closeIcon = painterResource(R.drawable.ic_x),
                checkIcon = painterResource(R.drawable.ic_check),
                isChecking = uiState.isCheckingAuth
            )
        }
    }
}

/**
 * Backward compatibility overload accepting ConfigManager directly
 */
@Composable
fun MainScreen(
    config: ConfigManager,
    modifier: Modifier = Modifier
) {
    val viewModel = remember(config) { MainViewModel(config) }
    MainScreen(viewModel = viewModel, modifier = modifier)
}