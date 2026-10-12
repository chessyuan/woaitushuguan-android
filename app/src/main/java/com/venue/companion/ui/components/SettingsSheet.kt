package com.venue.companion.ui.components

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.foundation.Image
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.venue.companion.R
import com.venue.companion.data.AuthParseResult
import com.venue.companion.ui.AuthUiState
import com.venue.companion.ui.theme.LocalThemeManager
import com.venue.companion.ui.theme.LocalThemeState
import com.venue.companion.ui.theme.PRESET_COLORS
import com.venue.companion.ui.theme.ThemeMode

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsBottomSheet(
    sheetState: SheetState,
    isConfigured: Boolean,
    authState: AuthUiState = if (isConfigured) AuthUiState.VALID else AuthUiState.UNCONFIGURED,
    isAuthExpired: Boolean = authState == AuthUiState.FAILED_OR_EXPIRED,
    isImportingAuth: Boolean = false,
    awaitingSecondLink: Boolean = authState == AuthUiState.AWAITING_SECOND_LINK,
    authImportStatus: String? = null,
    onDismissRequest: () -> Unit,
    onSaveAuth: (rawInput: String) -> AuthParseResult,
    onCheckAuth: () -> Unit,
    onClearAuth: () -> Unit,
    onStartReauthorize: () -> Unit = {},
    onRunDiagnostic: () -> Unit,
    diagnosticResult: String?,
    lastDiagnosticTrace: String? = null,
    isDiagnosing: Boolean,
    closeIcon: Painter,
    checkIcon: Painter,
    isChecking: Boolean
) {
    val themeManager = LocalThemeManager.current
    val themeState = LocalThemeState.current
    val clipboardManager = LocalClipboardManager.current
    var showReauthorize by remember { mutableStateOf(false) }

    val isAuthValid = isConfigured && authState == AuthUiState.VALID
    val showGuide = !isAuthValid || showReauthorize || awaitingSecondLink

    LaunchedEffect(isAuthValid) {
        if (isAuthValid) {
            showReauthorize = false
        }
    }

    var pasteText by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showClearDialog by remember { mutableStateOf(false) }
    var isDiagnosticExpanded by remember { mutableStateOf(false) }
    var watermarkInput by remember { mutableStateOf(themeState.watermarkText) }

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 6.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = (LocalConfiguration.current.screenHeightDp * 0.88f).dp)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 8.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "设置与偏好",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onDismissRequest),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = closeIcon,
                        contentDescription = "关闭",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // ================= 1. 授权管理 =================
            OneUiSectionTitle(title = "授权管理")

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val badgeState = when (authState) {
                        AuthUiState.VALID -> BadgeState.VALID
                        AuthUiState.FAILED_OR_EXPIRED -> BadgeState.EXPIRED
                        AuthUiState.VERIFYING -> BadgeState.CHECKING
                        AuthUiState.AWAITING_SECOND_LINK -> BadgeState.CONFIGURED_PENDING
                        AuthUiState.NETWORK_ERROR_PENDING -> BadgeState.CONFIGURED_PENDING
                        AuthUiState.UNCONFIGURED, AuthUiState.AWAITING_FIRST_LINK -> BadgeState.UNCONFIGURED
                        else -> if (isConfigured) BadgeState.CONFIGURED_PENDING else BadgeState.UNCONFIGURED
                    }

                    val badgeText = when (authState) {
                        AuthUiState.VALID -> "● 授权有效"
                        AuthUiState.FAILED_OR_EXPIRED -> "● 授权已失效"
                        AuthUiState.VERIFYING -> "● 正在核验"
                        AuthUiState.AWAITING_SECOND_LINK -> "● 待第二步授权"
                        AuthUiState.NETWORK_ERROR_PENDING -> "● 状态待确认"
                        AuthUiState.UNCONFIGURED, AuthUiState.AWAITING_FIRST_LINK -> "● 未配置"
                        else -> if (isConfigured) "● 已保存授权" else "● 未配置"
                    }

                    OneUiStatusBadge(
                        state = badgeState,
                        customText = badgeText
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = when {
                            isAuthValid -> "凭证通过 Android Keystore 加密存储，不回显明文"
                            awaitingSecondLink -> "已完成第一阶段，请扫码取得第二条新链接"
                            isConfigured -> "凭证已保存，点击下方检查确认有效性"
                            else -> "请在下方扫码并在输入框中粘贴授权链接"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (showGuide) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.40f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.Start,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (awaitingSecondLink) "还差最后一步" else "微信扫码获取授权",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center
                        )

                        if (awaitingSecondLink) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "第一次授权已完成，请使用同一个微信重新扫码，并粘贴第二条新链接。",
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(12.dp),
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Color.White,
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) {
                            Image(
                                painter = painterResource(R.drawable.auth_qr),
                                contentDescription = "微信官方授权二维码",
                                modifier = Modifier.size(260.dp).padding(10.dp)
                            )
                        }

                        Text(
                            text = "1. 打开微信中的“我去图书馆”公众号，进入任意选座页面，然后退出该页面。",
                            fontSize = 12.sp, lineHeight = 18.sp
                        )
                        Text(
                            text = "2. 使用刚才同一个微信扫描软件内的二维码。同一部手机操作时，可以先截图二维码，再在微信扫一扫中从相册识别。",
                            fontSize = 12.sp, lineHeight = 18.sp
                        )
                        Text(
                            text = "3. 扫码后点击页面右上角的“…”→“复制链接”。注意：复制的是完整网页链接，不是页面显示的文字。",
                            fontSize = 12.sp, lineHeight = 18.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "4. 返回本软件，点击“从剪贴板粘贴”，再点击“验证并保存授权”。",
                            fontSize = 12.sp, lineHeight = 18.sp
                        )

                        Text(
                            text = "部分账号可能需要连续授权两次。每次必须重新扫码取得新链接，不能重复使用旧链接。",
                            fontSize = 11.sp,
                            lineHeight = 17.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = checkIcon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "授权状态有效",
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "二维码已自动隐藏。需要更新时可点击下方重新授权。",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                OneUiSecondaryButton(
                    text = "重新授权（显示二维码）",
                    onClick = {
                        showReauthorize = true
                        onStartReauthorize()
                    }
                )
            }

            if (!authImportStatus.isNullOrBlank() && !awaitingSecondLink) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = authImportStatus,
                        fontSize = 12.sp, lineHeight = 18.sp,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            TextButton(
                onClick = {
                    pasteText = clipboardManager.getText()?.text.orEmpty()
                    errorMessage = if (pasteText.isBlank()) "剪贴板为空，请手动粘贴完整链接" else null
                },
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text("从剪贴板粘贴", fontSize = 13.sp)
            }
            Spacer(modifier = Modifier.height(4.dp))

            OutlinedTextField(
                value = pasteText,
                onValueChange = {
                    pasteText = it
                    if (errorMessage != null) errorMessage = null
                },
                placeholder = {
                    Text(
                        text = if (awaitingSecondLink) "请粘贴第二条新微信授权链接..." else "粘贴微信授权链接、Cookie 或会话凭证...",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(96.dp),
                shape = RoundedCornerShape(14.dp),
                maxLines = 3,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Password
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                )
            )

            if (!errorMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = errorMessage!!,
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            val buttonText = when {
                isImportingAuth -> "正在处理微信授权…"
                isChecking -> "正在核验授权…"
                awaitingSecondLink -> "验证第二条链接并保存"
                isConfigured && isAuthValid -> "更新授权凭证"
                else -> "验证并保存授权"
            }

            OneUiPrimaryButton(
                text = buttonText,
                onClick = {
                    val result = onSaveAuth(pasteText)
                    if (result.isValid) {
                        pasteText = ""
                        errorMessage = null
                    } else {
                        errorMessage = result.errorMessage ?: "凭证解析失败"
                    }
                },
                modifier = Modifier.height(50.dp),
                enabled = !isImportingAuth && !isChecking
            )

            if (isConfigured) {
                Spacer(modifier = Modifier.height(8.dp))
                OneUiSecondaryButton(
                    text = "检查授权状态",
                    onClick = onCheckAuth,
                    enabled = !isChecking && !isImportingAuth,
                    isLoading = isChecking,
                    loadingText = "正在检查..."
                )

                Spacer(modifier = Modifier.height(4.dp))
                TextButton(
                    onClick = { showClearDialog = true },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text(
                        text = "清除本机授权",
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
            Spacer(modifier = Modifier.height(14.dp))

            // ================= 2. 外观与个性化 =================
            OneUiSectionTitle(title = "外观与个性化")

            Text(
                text = "显示模式",
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ThemeMode.values().forEach { mode ->
                    val selected = themeState.themeMode == mode
                    FilterChip(
                        selected = selected,
                        onClick = { themeManager.setThemeMode(mode) },
                        label = { Text(mode.title, fontSize = 13.sp) },
                        shape = RoundedCornerShape(12.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "主题色彩",
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PRESET_COLORS.forEach { preset ->
                    val isSelected = !themeState.useDynamicColor &&
                            themeState.seedColorHex.equals(preset.hex, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(preset.color)
                            .clickable { themeManager.setSeedColor(preset.hex) }
                            .let {
                                if (isSelected) it.border(2.5.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                else it
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(
                                painter = checkIcon,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("动态壁纸取色", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Text("跟随系统壁纸色调自动变色 (Monet)", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = themeState.useDynamicColor,
                        onCheckedChange = { themeManager.setUseDynamicColor(it) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth().height(48.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("动态极光背景", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text("双正弦流光波带，开启省电模式自动降级", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(
                    checked = themeState.isAuroraAnimated,
                    onCheckedChange = { themeManager.setAuroraAnimated(it) }
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth().height(48.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("斜向重复水印", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text("-30° 错位密铺水印，保护屏幕隐私", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(
                    checked = themeState.isWatermarkEnabled,
                    onCheckedChange = { themeManager.setWatermarkEnabled(it) }
                )
            }

            if (themeState.isWatermarkEnabled) {
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = watermarkInput,
                    onValueChange = {
                        watermarkInput = it
                        themeManager.setWatermarkText(it)
                    },
                    label = { Text("自定义水印文字", fontSize = 12.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
            Spacer(modifier = Modifier.height(14.dp))

            // ================= 3. 网络与授权诊断 =================
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { isDiagnosticExpanded = !isDiagnosticExpanded }
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "网络连接诊断与解析排查",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isDiagnosticExpanded) "收起 ▲" else "展开 ▼",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    AnimatedVisibility(
                        visible = isDiagnosticExpanded,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        Column(modifier = Modifier.padding(top = 10.dp)) {
                            Text(
                                text = "检测本机与服务网关的 DNS 解析与连接延迟，不回显个人敏感凭据。",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(8.dp))

                            OneUiSecondaryButton(
                                text = "执行网络连通测试",
                                onClick = onRunDiagnostic,
                                enabled = !isDiagnosing,
                                isLoading = isDiagnosing,
                                loadingText = "测试中..."
                            )

                            if (!diagnosticResult.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = diagnosticResult,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }

                            if (!lastDiagnosticTrace.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "最近解析阶段摘要: $lastDiagnosticTrace",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
            Spacer(modifier = Modifier.height(14.dp))

            // ================= 4. 关于 =================
            OneUiSectionTitle(title = "关于")

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("应用名称", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("我爱图书馆", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("版本", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("1.2.3 (One UI 7/8)", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "本工具为非官方开源辅助工具，仅供个人手动到馆使用，不包含自动选座、定时任务或后台常驻服务。所有凭证仅在本地安全加密，严禁用于商业用途。",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        lineHeight = 16.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = {
                Text(text = "确认清除授权？", fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    text = "这将从本机彻底删除已加密保存的授权信息，清除后需重新导入。此操作不影响官方服务本身。",
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearDialog = false
                        onClearAuth()
                        pasteText = ""
                        errorMessage = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("确认清除")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { showClearDialog = false },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("取消")
                }
            },
            shape = RoundedCornerShape(20.dp)
        )
    }
}