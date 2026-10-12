package com.venue.companion

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import com.venue.companion.data.AuthParseResult
import com.venue.companion.data.ConfigManager
import com.venue.companion.ui.MainScreen
import com.venue.companion.ui.MainViewModel
import com.venue.companion.ui.AuthUiState
import com.venue.companion.ui.components.SettingsBottomSheet
import com.venue.companion.ui.theme.ThemeManager
import com.venue.companion.ui.theme.ThemeMode
import com.venue.companion.ui.theme.WoAiTuShuGuanTheme
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

@OptIn(ExperimentalMaterial3Api::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class UiScreenshotTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var config: ConfigManager
    private lateinit var themeManager: ThemeManager
    private val outputDir = File("D:/Desktop/小工程/我爱图书馆/outputs/screenshots")

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        config = ConfigManager(context)
        themeManager = ThemeManager.getInstance(context)
        outputDir.mkdirs()
    }

    private fun saveBitmap(bitmap: Bitmap, filename: String) {
        val file = File(outputDir, filename)
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        println("Saved screenshot to: ${file.absolutePath}")
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp")
    fun testCaptureLightUnconfigured() {
        config.clearAuth()
        themeManager.setThemeMode(ThemeMode.LIGHT)
        val vm = MainViewModel(config)
        composeTestRule.setContent {
            WoAiTuShuGuanTheme(themeManager = themeManager) {
                MainScreen(viewModel = vm)
            }
        }
        composeTestRule.waitForIdle()
        val bitmap = composeTestRule.onRoot().captureToImage().asAndroidBitmap()
        saveBitmap(bitmap, "01_main_light_unconfigured.png")
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp")
    fun testCaptureDarkUnconfigured() {
        config.clearAuth()
        themeManager.setThemeMode(ThemeMode.DARK)
        val vm = MainViewModel(config)
        composeTestRule.setContent {
            WoAiTuShuGuanTheme(themeManager = themeManager) {
                MainScreen(viewModel = vm)
            }
        }
        composeTestRule.waitForIdle()
        val bitmap = composeTestRule.onRoot().captureToImage().asAndroidBitmap()
        saveBitmap(bitmap, "02_main_dark_unconfigured.png")
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp")
    fun testCaptureAmoledUnconfigured() {
        config.clearAuth()
        themeManager.setThemeMode(ThemeMode.AMOLED)
        val vm = MainViewModel(config)
        composeTestRule.setContent {
            WoAiTuShuGuanTheme(themeManager = themeManager) {
                MainScreen(viewModel = vm)
            }
        }
        composeTestRule.waitForIdle()
        val bitmap = composeTestRule.onRoot().captureToImage().asAndroidBitmap()
        saveBitmap(bitmap, "03_main_amoled_unconfigured.png")
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp")
    fun testCaptureLightConfigured() {
        config.saveAuth("token_abc_mock", "server_xyz_mock")
        config.recordOperation("到馆验证成功", true)
        themeManager.setThemeMode(ThemeMode.LIGHT)
        val vm = MainViewModel(config)
        composeTestRule.setContent {
            WoAiTuShuGuanTheme(themeManager = themeManager) {
                MainScreen(viewModel = vm)
            }
        }
        composeTestRule.waitForIdle()
        val bitmap = composeTestRule.onRoot().captureToImage().asAndroidBitmap()
        saveBitmap(bitmap, "04_main_light_configured.png")
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp")
    fun testCaptureDarkConfigured() {
        config.saveAuth("token_abc_mock", "server_xyz_mock")
        config.recordOperation("到馆验证成功", true)
        themeManager.setThemeMode(ThemeMode.DARK)
        val vm = MainViewModel(config)
        composeTestRule.setContent {
            WoAiTuShuGuanTheme(themeManager = themeManager) {
                MainScreen(viewModel = vm)
            }
        }
        composeTestRule.waitForIdle()
        val bitmap = composeTestRule.onRoot().captureToImage().asAndroidBitmap()
        saveBitmap(bitmap, "05_main_dark_configured.png")
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp")
    fun testCaptureSmallScreen360dp() {
        config.clearAuth()
        themeManager.setThemeMode(ThemeMode.LIGHT)
        val vm = MainViewModel(config)
        composeTestRule.setContent {
            WoAiTuShuGuanTheme(themeManager = themeManager) {
                MainScreen(viewModel = vm)
            }
        }
        composeTestRule.waitForIdle()
        val bitmap = composeTestRule.onRoot().captureToImage().asAndroidBitmap()
        saveBitmap(bitmap, "06_small_screen_360dp.png")
    }

    @Test
    @Config(qualifiers = "w840dp-h1200dp")
    fun testCaptureTabletExpanded() {
        config.saveAuth("token_abc_mock", "server_xyz_mock")
        themeManager.setThemeMode(ThemeMode.LIGHT)
        val vm = MainViewModel(config)
        composeTestRule.setContent {
            WoAiTuShuGuanTheme(themeManager = themeManager) {
                MainScreen(viewModel = vm)
            }
        }
        composeTestRule.waitForIdle()
        val bitmap = composeTestRule.onRoot().captureToImage().asAndroidBitmap()
        saveBitmap(bitmap, "07_tablet_expanded_840dp.png")
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp")
    fun testCaptureWatermarkEnabled() {
        config.saveAuth("token_abc_mock", "server_xyz_mock")
        themeManager.setThemeMode(ThemeMode.LIGHT)
        config.saveIdentity(com.venue.companion.network.WatermarkIdentity.verified("STU20249999", "TEST"))
        val vm = MainViewModel(config)
        composeTestRule.setContent {
            WoAiTuShuGuanTheme(themeManager = themeManager) {
                MainScreen(viewModel = vm)
            }
        }
        composeTestRule.waitForIdle()
        val bitmap = composeTestRule.onRoot().captureToImage().asAndroidBitmap()
        saveBitmap(bitmap, "08_watermark_diagonal_preview.png")
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp")
    fun testCaptureSettingsSheet() {
        themeManager.setThemeMode(ThemeMode.LIGHT)
        composeTestRule.setContent {
            WoAiTuShuGuanTheme(themeManager = themeManager) {
                val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                SettingsBottomSheet(
                    sheetState = sheetState,
                    isConfigured = true,
                    onDismissRequest = {},
                    onSaveAuth = { AuthParseResult(null, null, false) },
                    onCheckAuth = {},
                    onClearAuth = {},
                    onRunDiagnostic = {},
                    diagnosticResult = "连通正常 · 网关延迟 76ms",
                    isDiagnosing = false,
                    closeIcon = painterResource(R.drawable.ic_x),
                    checkIcon = painterResource(R.drawable.ic_check),
                    isChecking = false
                )
            }
        }
        composeTestRule.waitForIdle()
        val bitmap = composeTestRule.onRoot().captureToImage().asAndroidBitmap()
        saveBitmap(bitmap, "09_settings_bottom_sheet_light.png")
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp")
    fun testCaptureWeChatAuthorizationGuide() {
        themeManager.setThemeMode(ThemeMode.LIGHT)
        composeTestRule.setContent {
            WoAiTuShuGuanTheme(themeManager = themeManager) {
                val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                SettingsBottomSheet(
                    sheetState = sheetState,
                    isConfigured = false,
                    onDismissRequest = {},
                    onSaveAuth = { AuthParseResult(null, null, false) },
                    onCheckAuth = {},
                    onClearAuth = {},
                    onRunDiagnostic = {},
                    diagnosticResult = null,
                    isDiagnosing = false,
                    closeIcon = painterResource(R.drawable.ic_x),
                    checkIcon = painterResource(R.drawable.ic_check),
                    isChecking = false
                )
            }
        }
        composeTestRule.waitForIdle()
        val bitmap = composeTestRule.onRoot().captureToImage().asAndroidBitmap()
        saveBitmap(bitmap, "10_wechat_authorization_guide.png")
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp")
    fun testCaptureWeChatAuthSecondStageAwaiting() {
        themeManager.setThemeMode(ThemeMode.LIGHT)
        composeTestRule.setContent {
            WoAiTuShuGuanTheme(themeManager = themeManager) {
                val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                SettingsBottomSheet(
                    sheetState = sheetState,
                    isConfigured = false,
                    authState = AuthUiState.AWAITING_SECOND_LINK,
                    awaitingSecondLink = true,
                    authImportStatus = null,
                    onDismissRequest = {},
                    onSaveAuth = { AuthParseResult(null, null, false) },
                    onCheckAuth = {},
                    onClearAuth = {},
                    onRunDiagnostic = {},
                    diagnosticResult = null,
                    isDiagnosing = false,
                    closeIcon = painterResource(R.drawable.ic_x),
                    checkIcon = painterResource(R.drawable.ic_check),
                    isChecking = false
                )
            }
        }
        composeTestRule.waitForIdle()
        val bitmap = composeTestRule.onRoot().captureToImage().asAndroidBitmap()
        saveBitmap(bitmap, "11_wechat_auth_second_stage_awaiting.png")
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp")
    fun testCaptureWeChatAuthValidQrHidden() {
        themeManager.setThemeMode(ThemeMode.LIGHT)
        composeTestRule.setContent {
            WoAiTuShuGuanTheme(themeManager = themeManager) {
                val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                SettingsBottomSheet(
                    sheetState = sheetState,
                    isConfigured = true,
                    authState = AuthUiState.VALID,
                    authImportStatus = "微信授权成功，二维码已自动隐藏",
                    onDismissRequest = {},
                    onSaveAuth = { AuthParseResult(null, null, false) },
                    onCheckAuth = {},
                    onClearAuth = {},
                    onRunDiagnostic = {},
                    diagnosticResult = null,
                    isDiagnosing = false,
                    closeIcon = painterResource(R.drawable.ic_x),
                    checkIcon = painterResource(R.drawable.ic_check),
                    isChecking = false
                )
            }
        }
        composeTestRule.waitForIdle()
        val bitmap = composeTestRule.onRoot().captureToImage().asAndroidBitmap()
        saveBitmap(bitmap, "12_wechat_auth_valid_qr_hidden.png")
    }
}
