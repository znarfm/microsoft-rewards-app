package com.znarfm.bing.utils

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebView
import com.znarfm.bing.ui.SearchViewModel
import com.znarfm.bing.ui.theme.AppThemeMode
import com.znarfm.bing.ui.theme.isDarkTheme
import kotlin.math.abs

private const val WEBVIEW_LIGHT_BG_ARGB: Int = 0xFFFFFFFF.toInt()
private const val WEBVIEW_DARK_BG_ARGB: Int = 0xFF111318.toInt()
private const val WEBVIEW_AMOLED_BG_ARGB: Int = 0xFF000000.toInt()

/**
 * Pure, JVM-testable helper determining whether WebView darkening should be active.
 */
fun shouldUseWebViewDarkMode(
    webViewDarkMode: Boolean,
    themeMode: AppThemeMode,
    systemDark: Boolean
): Boolean = webViewDarkMode && isDarkTheme(themeMode, systemDark)

/**
 * Pure, JVM-testable helper resolving the WebView background color to avoid load flashes.
 */
fun resolveWebViewBackgroundArgb(useDarkWebView: Boolean, themeMode: AppThemeMode): Int = when {
    !useDarkWebView -> WEBVIEW_LIGHT_BG_ARGB
    themeMode == AppThemeMode.AMOLED -> WEBVIEW_AMOLED_BG_ARGB
    else -> WEBVIEW_DARK_BG_ARGB
}

/**
 * Pure, JVM-testable math and guards for WebView pull-to-refresh gestures.
 */
object WebViewPullToRefresh {
    fun computePullFraction(dragDyPx: Float, thresholdPx: Float): Float {
        if (dragDyPx <= 0f || thresholdPx <= 0f) return 0f
        return (dragDyPx / thresholdPx).coerceIn(0f, 1.5f)
    }

    fun shouldTriggerRefresh(pullFraction: Float, isEnabled: Boolean): Boolean =
        isEnabled && pullFraction >= 1f

    fun canStartPull(
        scrollY: Int,
        isEnabled: Boolean,
        pointerCount: Int,
        canScrollUp: Boolean = false
    ): Boolean = isEnabled && scrollY <= 0 && !canScrollUp && pointerCount == 1

    fun isTopOverscroll(
        isTouchEvent: Boolean,
        deltaX: Int,
        deltaY: Int,
        scrollY: Int
    ): Boolean = isTouchEvent && deltaY < 0 && scrollY <= 0 && abs(deltaY) >= abs(deltaX)

    fun shouldEngagePull(
        canPullFromTop: Boolean,
        hasTopOverscroll: Boolean,
        canScrollUp: Boolean,
        scrollY: Int,
        dy: Float,
        dx: Float,
        touchSlop: Float
    ): Boolean =
        canPullFromTop &&
            hasTopOverscroll &&
            !canScrollUp &&
            scrollY <= 0 &&
            dy > touchSlop &&
            dy > dx * 1.5f
}

/**
 * Applies shared layout, cookie, user-agent, and security settings to an in-app [WebView].
 */
@SuppressLint("SetJavaScriptEnabled")
fun WebView.configureRewardsWebView() {
    layoutParams = ViewGroup.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.MATCH_PARENT
    )
    CookieManager.getInstance().setAcceptCookie(true)
    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
    settings.userAgentString = SearchViewModel.sanitizeUserAgent(settings.userAgentString)
    settings.javaScriptEnabled = true
    settings.domStorageEnabled = true
    settings.allowFileAccess = false
    settings.allowContentAccess = false
}

/**
 * Applies algorithmic darkening (API 33+) or force dark (API 29..32) and matching background color.
 */
fun WebView.applyWebViewDarkMode(useDarkWebView: Boolean, themeMode: AppThemeMode) {
    setBackgroundColor(resolveWebViewBackgroundArgb(useDarkWebView, themeMode))
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        settings.isAlgorithmicDarkeningAllowed = useDarkWebView
    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        @Suppress("DEPRECATION")
        settings.forceDark = if (useDarkWebView) {
            WebSettings.FORCE_DARK_ON
        } else {
            WebSettings.FORCE_DARK_OFF
        }
    }
}

/**
 * [WebView] subclass that reports active touch-driven top overscroll so pull-to-refresh
 * does not hijack upward scrolling in root or inner DOM scroll containers.
 */
class PullToRefreshWebView(context: Context) : WebView(context) {
    var onTopOverscroll: (() -> Unit)? = null

    override fun overScrollBy(
        deltaX: Int,
        deltaY: Int,
        scrollX: Int,
        scrollY: Int,
        scrollRangeX: Int,
        scrollRangeY: Int,
        maxOverScrollX: Int,
        maxOverScrollY: Int,
        isTouchEvent: Boolean
    ): Boolean {
        if (WebViewPullToRefresh.isTopOverscroll(isTouchEvent, deltaX, deltaY, scrollY)) {
            onTopOverscroll?.invoke()
        }
        return super.overScrollBy(
            deltaX,
            deltaY,
            scrollX,
            scrollY,
            scrollRangeX,
            scrollRangeY,
            maxOverScrollX,
            maxOverScrollY,
            isTouchEvent
        )
    }
}

/**
 * Bridges top-of-page overscrolled downward drags on a [WebView] to Compose pull-to-refresh state.
 */
@SuppressLint("ClickableViewAccessibility")
fun WebView.attachPullToRefreshTouchBridge(
    thresholdPx: Float,
    isEnabled: () -> Boolean,
    onPullFraction: (Float) -> Unit,
    onRelease: (shouldRefresh: Boolean) -> Unit
) {
    val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    var startX = 0f
    var startY = 0f
    var pullStartY = 0f
    var isPulling = false
    var canPullFromTop = false
    var hasTopOverscroll = false
    var lastFraction = 0f

    val ptrWebView = this as? PullToRefreshWebView
    ptrWebView?.onTopOverscroll = {
        if (canPullFromTop && !isPulling && isEnabled()) {
            hasTopOverscroll = true
        }
    }

    setOnTouchListener { view, event ->
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                startX = event.x
                startY = event.y
                pullStartY = event.y
                isPulling = false
                hasTopOverscroll = false
                lastFraction = 0f
                canPullFromTop = WebViewPullToRefresh.canStartPull(
                    scrollY = view.scrollY,
                    isEnabled = isEnabled(),
                    pointerCount = event.pointerCount,
                    canScrollUp = view.canScrollVertically(-1)
                )
                false
            }

            MotionEvent.ACTION_MOVE -> {
                if (!isEnabled() || event.pointerCount > 1) {
                    if (isPulling) {
                        isPulling = false
                        lastFraction = 0f
                        onRelease(false)
                    }
                    canPullFromTop = false
                    hasTopOverscroll = false
                    return@setOnTouchListener false
                }

                val dy = event.y - startY
                val dx = abs(event.x - startX)

                if (!isPulling) {
                    val canScrollUp = view.canScrollVertically(-1)
                    if (!canPullFromTop || view.scrollY > 0 || canScrollUp) {
                        canPullFromTop = false
                        hasTopOverscroll = false
                        return@setOnTouchListener false
                    }
                    if (WebViewPullToRefresh.shouldEngagePull(
                            canPullFromTop = canPullFromTop,
                            hasTopOverscroll = hasTopOverscroll,
                            canScrollUp = canScrollUp,
                            scrollY = view.scrollY,
                            dy = dy,
                            dx = dx,
                            touchSlop = touchSlop
                        )
                    ) {
                        isPulling = true
                        pullStartY = event.y
                        val cancelEvent = MotionEvent.obtain(event).apply {
                            action = MotionEvent.ACTION_CANCEL
                        }
                        view.onTouchEvent(cancelEvent)
                        cancelEvent.recycle()
                        lastFraction = 0f
                        onPullFraction(0f)
                        return@setOnTouchListener true
                    } else if (dy < -touchSlop || dx > touchSlop) {
                        canPullFromTop = false
                        hasTopOverscroll = false
                        return@setOnTouchListener false
                    }
                    return@setOnTouchListener false
                }

                val pullDy = event.y - pullStartY
                lastFraction = WebViewPullToRefresh.computePullFraction(pullDy, thresholdPx)
                onPullFraction(lastFraction)
                true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                canPullFromTop = false
                hasTopOverscroll = false
                if (isPulling) {
                    isPulling = false
                    val shouldRefresh = event.actionMasked == MotionEvent.ACTION_UP &&
                        WebViewPullToRefresh.shouldTriggerRefresh(lastFraction, isEnabled())
                    lastFraction = 0f
                    onRelease(shouldRefresh)
                    true
                } else {
                    false
                }
            }

            else -> false
        }
    }
}

