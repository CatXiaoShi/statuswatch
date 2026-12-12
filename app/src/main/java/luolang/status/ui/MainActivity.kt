package luolang.status.ui

import android.Manifest
import android.content.ContentValues
import android.content.Intent
import android.graphics.Bitmap
import android.os.Environment
import android.provider.MediaStore
import android.view.PixelCopy
import android.widget.Toast
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.SideEffect
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import luolang.status.data.DarkModeSetting
import luolang.status.data.PermissionMode
import luolang.status.data.SettingsStore
import luolang.status.monitor.Engine
import luolang.status.monitor.Mode
import luolang.status.monitor.Monitor
import luolang.status.service.MonitorService
import luolang.status.ui.components.AppBackground
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private enum class Gate { Checking, NeedsPermission, Ready }

private const val EXTRA_SHOT = "shot"

class MainActivity : ComponentActivity() {

    /** 每次回到前台自增，用来触发一次授权状态复查。 */
    private var resumeTick by mutableIntStateOf(0)

    override fun onResume() {
        super.onResume()
        resumeTick++
    }

    private val pickImage = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) saveBackground(uri)
    }

    private val overlayPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { }

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleCaptureIntent()
    }

    /** 支持通过 `am start --es shot <名字>` 触发一次界面截图，便于生成文档配图。 */
    private fun handleCaptureIntent() {
        val name = intent?.getStringExtra(EXTRA_SHOT) ?: return
        intent?.removeExtra(EXTRA_SHOT)
        window.decorView.postDelayed({ runCatching { captureWindow(name) } }, 2000L)
    }

    /** 用 PixelCopy 截取本应用窗口（不含系统悬浮窗），存到相册。 */
    fun captureWindow(name: String) {
        val view = window.decorView
        if (view.width <= 0 || view.height <= 0) return
        if (!view.isAttachedToWindow || view.windowToken == null) return
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        val handler = android.os.Handler(mainLooper)
        runCatching {
            PixelCopy.request(
            window,
            bitmap,
                { result ->
                    if (result == PixelCopy.SUCCESS) {
                        runCatching { saveToGallery(bitmap, name) }
                        Toast.makeText(this, "截图已保存到相册", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(this, "截图失败：$result", Toast.LENGTH_SHORT).show()
                    }
                },
                handler,
            )
        }
    }

    private fun saveToGallery(bitmap: Bitmap, name: String) {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "statuswatch_$name.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(
                MediaStore.Images.Media.RELATIVE_PATH,
                Environment.DIRECTORY_PICTURES + "/洛水流汐",
            )
        }
        val uri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: return
        contentResolver.openOutputStream(uri)?.use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SettingsStore.init(this)
        MonitorService.start(this)
        handleCaptureIntent()

        setContent {
            val settings = SettingsStore.state
            val dark = when (settings.darkMode) {
                DarkModeSetting.DARK -> true
                DarkModeSetting.LIGHT -> false
                DarkModeSetting.SYSTEM -> isSystemInDarkTheme()
            }

            SideEffect {
                // 手动深色模式下同步状态栏 / 导航栏图标颜色
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.isAppearanceLightStatusBars = !dark
                controller.isAppearanceLightNavigationBars = !dark
            }

            WatchTheme(settings) {
                AppBackground(settings = settings, dark = dark) {
                    AppContent()
                }
            }
        }
    }

    @Composable
    private fun AppContent() {
        val settings = SettingsStore.state
        var gate by remember { mutableStateOf(Gate.Checking) }
        var nonce by remember { mutableIntStateOf(0) }
        val permissionMode = settings.permissionMode
        val scope = rememberCoroutineScope()
        // 每次自动拉起弹窗只做一次，避免重组时反复弹窗
        var autoRequested by remember { mutableStateOf(false) }

        // 授权结果一到就重新检测，模式和拦截页都会跟着刷新
        DisposableEffect(Unit) {
            Engine.onModeChanged = { nonce++ }
            onDispose { Engine.onModeChanged = null }
        }

        // 从 Shizuku 管理器切回来时补一次检查（弹窗授权后回调不一定能收到）
        LaunchedEffect(resumeTick) {
            if (Engine.recheckShizuku()) nonce++
        }

        LaunchedEffect(permissionMode, nonce) {
            gate = Gate.Checking
            val mode = withContext(Dispatchers.IO) {
                Engine.detect(this@MainActivity, permissionMode)
            }
            gate = if (mode == Mode.NORMAL && permissionMode != PermissionMode.NORMAL) {
                Gate.NeedsPermission
            } else {
                Gate.Ready
            }
            // 用户显式选择 Shizuku 模式且尚未授权时，主动拉起一次授权弹窗
            if (!autoRequested &&
                permissionMode == PermissionMode.SHIZUKU &&
                SettingsStore.state.shizukuEnabled &&
                Engine.shizukuInstalled && !Engine.shizukuGranted
            ) {
                autoRequested = true
                requestShizukuWithPolling(scope) { nonce++ }
            }
            if (gate == Gate.Ready) {
                MonitorService.start(this@MainActivity)
                if (!MonitorService.notificationsAllowed(this@MainActivity) &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                ) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        }

        val actions = AppActions(
            showAbout = {},
            retryMode = { nonce++ },
            useNormalMode = {
                SettingsStore.update { it.copy(permissionMode = PermissionMode.NORMAL) }
            },
            requestShizuku = {
                if (!SettingsStore.state.shizukuEnabled) {
                    SettingsStore.update { it.copy(shizukuEnabled = true) }
                }
                requestShizukuWithPolling(scope) { nonce++ }
            },
            requestOverlay = {
                runCatching {
                    overlayPermissionLauncher.launch(
                        Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:$packageName"),
                        ),
                    )
                }
            },
            requestNotifications = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            },
            pickBackground = { runCatching { pickImage.launch("image/*") } },
            exit = {
                runCatching { MonitorService.stop(this@MainActivity) }
                finishAffinity()
                Process.killProcess(Process.myPid())
            },
        )

        when (gate) {
            Gate.Checking -> SplashScreen()
            Gate.NeedsPermission -> RootBlockScreen(
                onRetry = { nonce++ },
                onUseNormal = {
                    SettingsStore.update { it.copy(permissionMode = PermissionMode.NORMAL) }
                    nonce++
                },
                onExit = {
                    finishAffinity()
                    Process.killProcess(Process.myPid())
                },
                onRequestShizuku = {
                    if (!SettingsStore.state.shizukuEnabled) {
                        SettingsStore.update { it.copy(shizukuEnabled = true) }
                    }
                    requestShizukuWithPolling(scope) { nonce++ }
                },
                requesting = false,
            )

            Gate.Ready -> AppRoot(
                state = Monitor.state,
                settings = settings,
                actions = actions,
            )
        }
    }

    /**
     * 请求 Shizuku 授权并轮询结果。
     *
     * 授权弹窗属于 Shizuku 管理器，结果回调在本应用侧不一定能收到（不同分支实现有差异），
     * 所以这里以真实能力探测为准：授权一旦生效就刷新界面，超时则给出可操作的提示。
     */
    private fun requestShizukuWithPolling(scope: CoroutineScope, onGranted: () -> Unit) {
        val started = Engine.requestShizuku()
        if (!started) {
            Toast.makeText(this, "Shizuku 服务未运行，请先打开 Shizuku 并启动服务", Toast.LENGTH_LONG).show()
            return
        }
        scope.launch {
            repeat(50) {
                delay(400)
                if (Engine.recheckShizuku()) {
                    onGranted()
                    return@launch
                }
            }
            Toast.makeText(
                this@MainActivity,
                "还没有拿到授权，请在 Shizuku 里确认「洛水流汐」已允许",
                Toast.LENGTH_LONG,
            ).show()
        }
    }

    /** 把选中的图片复制到应用私有目录，并清理旧底图。 */
    private fun saveBackground(uri: Uri) {
        lifecycleScope.launch {
            val path = withContext(Dispatchers.IO) {
                runCatching {
                    val dir = File(filesDir, "backgrounds").apply { mkdirs() }
                    val target = File(dir, "bg_${System.currentTimeMillis()}.img")
                    contentResolver.openInputStream(uri)?.use { input ->
                        target.outputStream().use { output -> input.copyTo(output) }
                    } ?: return@runCatching null
                    dir.listFiles()?.forEach { f ->
                        if (f.absolutePath != target.absolutePath) f.delete()
                    }
                    target.absolutePath
                }.getOrNull()
            }
            if (path != null) {
                SettingsStore.update { it.copy(backgroundPath = path) }
            }
        }
    }
}
