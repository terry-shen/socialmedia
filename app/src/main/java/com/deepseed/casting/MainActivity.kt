package com.deepseed.casting

import android.graphics.Color
import android.os.Bundle
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.ui.platform.ComposeView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.deepseed.casting.ui.CastingApp
import com.deepseed.casting.ui.theme.CastingTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

interface FullscreenHost {
    /** 网页 HTML5 全屏（WebChromeClient.onShowCustomView）当前是否在显示。 */
    val customViewVisible: StateFlow<Boolean>
    fun showCustomView(view: View, callback: WebChromeClient.CustomViewCallback)
    fun hideCustomView()
    /** Compose 侧请求/释放沉浸式全屏（目前仅电台播放页使用）。 */
    fun setComposeImmersive(enabled: Boolean)
    /**
     * 网页端进入/退出 famelack 的播放器状态（html.video-open）。
     * 手机端只在播放器打开时允许横屏，其余时间保持竖屏，避免站点显示
     * "Turn your phone upright to continue" 的竖屏引导遮罩。
     * App 不再因为点击频道/开始播放而自动隐藏标题栏或进入沉浸式全屏；
     * 站点自己的全屏按钮仍通过 onShowCustomView 进入原生全屏。
     */
    fun setWebVideoOpen(open: Boolean)
}

class MainActivity : ComponentActivity(), FullscreenHost {
    private val viewModel: AppViewModel by viewModels()

    private var fullscreenContainer: FrameLayout? = null
    private var customView: View? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null
    private var customShowing = false
    private var composeImmersive = false
    private var webVideoOpen = false
    private var backCallback: OnBackPressedCallback? = null

    private val _customViewVisible = MutableStateFlow(false)
    override val customViewVisible: StateFlow<Boolean> = _customViewVisible.asStateFlow()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        val root = FrameLayout(this)
        val composeView = ComposeView(this)
        val container = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            visibility = View.GONE
        }
        root.addView(
            composeView,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        root.addView(
            container,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        setContentView(root)
        fullscreenContainer = container
        applyOrientationPolicy()

        composeView.setContent {
            CastingTheme {
                CastingApp(viewModel = viewModel, host = this@MainActivity)
            }
        }

        val callback = object : OnBackPressedCallback(false) {
            override fun handleOnBackPressed() {
                hideCustomView()
            }
        }
        backCallback = callback
        onBackPressedDispatcher.addCallback(this, callback)
    }

    override fun showCustomView(view: View, callback: WebChromeClient.CustomViewCallback) {
        if (customShowing) {
            callback.onCustomViewHidden()
            return
        }
        val container = fullscreenContainer
        if (container == null) {
            callback.onCustomViewHidden()
            return
        }
        customView = view
        customViewCallback = callback
        customShowing = true
        (view.parent as? ViewGroup)?.removeView(view)
        container.removeAllViews()
        container.addView(
            view,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        container.visibility = View.VISIBLE
        container.bringToFront()
        backCallback?.isEnabled = true
        _customViewVisible.value = true
        applyOrientationPolicy()
        applyImmersive()
    }

    override fun hideCustomView() {
        if (!customShowing) return
        val container = fullscreenContainer
        val view = customView
        val callback = customViewCallback
        customShowing = false
        customView = null
        customViewCallback = null
        if (view != null) {
            (view.parent as? ViewGroup)?.removeView(view)
        }
        container?.removeAllViews()
        container?.visibility = View.GONE
        backCallback?.isEnabled = false
        _customViewVisible.value = false
        callback?.onCustomViewHidden()
        applyOrientationPolicy()
        applyImmersive()
    }

    override fun setComposeImmersive(enabled: Boolean) {
        if (composeImmersive == enabled) return
        composeImmersive = enabled
        applyImmersive()
    }

    override fun setWebVideoOpen(open: Boolean) {
        if (webVideoOpen == open) return
        webVideoOpen = open
        applyOrientationPolicy()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        applyOrientationPolicy()
    }

    /**
     * famelack 的手机页在横屏且没有打开播放器时会显示 rotate-overlay 并隐藏页面内容。
     * 手机端因此固定竖屏；只有站内播放器打开（html.video-open）或站点原生全屏时才允许旋转。
     * Pad 不锁定方向，保留自适应布局。
     */
    private fun applyOrientationPolicy() {
        val desired = when {
            !isPhoneDevice() -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            webVideoOpen || customShowing -> ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
            else -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
        if (requestedOrientation != desired) {
            requestedOrientation = desired
        }
    }

    private fun isPhoneDevice(): Boolean =
        resources.configuration.smallestScreenWidthDp < PHONE_MAX_SMALLEST_WIDTH_DP

    private fun applyImmersive() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        if (composeImmersive || customShowing) {
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    override fun onDestroy() {
        if (customShowing) {
            hideCustomView()
        }
        super.onDestroy()
    }

    private companion object {
        /** 与 famelack 手机判定阈值一致（最短边 < 600dp 视为手机）。 */
        const val PHONE_MAX_SMALLEST_WIDTH_DP = 600
    }
}
