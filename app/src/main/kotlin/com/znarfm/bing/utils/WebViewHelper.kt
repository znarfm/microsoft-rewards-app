package com.znarfm.bing.utils

import android.annotation.SuppressLint
import android.os.Build
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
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
        canScrollUp: Boolean = false,
        innerCanScrollUp: Boolean = false
    ): Boolean = isEnabled && scrollY <= 0 && !canScrollUp && !innerCanScrollUp && pointerCount == 1

    fun shouldEngagePull(
        canPullFromTop: Boolean,
        canScrollUp: Boolean,
        innerCanScrollUp: Boolean,
        scrollY: Int,
        dy: Float,
        dx: Float,
        pullSlop: Float
    ): Boolean =
        canPullFromTop &&
            !canScrollUp &&
            !innerCanScrollUp &&
            scrollY <= 0 &&
            dy > pullSlop &&
            dy > dx * 1.8f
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
 * Minimal JS bridge updated on passive `touchstart`/`scroll` events so pull-to-refresh
 * respects inner CSS scroll containers (`overflow-y: auto`/`scroll`) without relying on
 * inconsistent Chromium `overScrollBy` callbacks.
 */
class WebViewScrollBridge {
    @Volatile
    var canScrollUp: Boolean = false

    @JavascriptInterface
    fun reportCanScrollUp(value: Boolean) {
        canScrollUp = value
    }

    companion object {
        const val JS_NAME: String = "__bingPtrBridge"

        const val SCROLL_PROBE_JS: String = """
            (function() {
              if (window.__bingPtrBound) return;
              window.__bingPtrBound = true;
              function isScrollableY(el) {
                var s = window.getComputedStyle(el);
                var oy = s && s.overflowY;
                return (oy === 'auto' || oy === 'scroll' || oy === 'overlay') && el.scrollHeight > el.clientHeight;
              }
              function canTargetScrollUp(target) {
                if ((window.scrollY || 0) > 1) return true;
                var docEl = document.scrollingElement || document.documentElement;
                if (docEl && docEl.scrollTop > 1) return true;
                var el = target && target.nodeType === 1 ? target : (target && target.parentElement);
                while (el && el !== document.documentElement && el !== document.body) {
                  if (el.scrollTop > 1 && isScrollableY(el)) return true;
                  el = el.parentElement;
                }
                return false;
              }
              function report(target) {
                if (window.__bingPtrBridge && window.__bingPtrBridge.reportCanScrollUp) {
                  window.__bingPtrBridge.reportCanScrollUp(canTargetScrollUp(target));
                }
              }
              document.addEventListener('touchstart', function(e) { report(e.target); }, { capture: true, passive: true });
              document.addEventListener('scroll', function(e) { report(e.target); }, { capture: true, passive: true });
              report(null);
            })();
        """
    }
}

/**
 * Bridges top-of-page downward drags on a [WebView] to Compose pull-to-refresh state,
 * respecting both native vertical scroll and inner DOM scroll containers.
 */
@SuppressLint("ClickableViewAccessibility")
fun WebView.attachPullToRefreshTouchBridge(
    thresholdPx: Float,
    isEnabled: () -> Boolean,
    isInnerScrollUp: () -> Boolean = { false },
    onPullFraction: (Float) -> Unit,
    onRelease: (shouldRefresh: Boolean) -> Unit
) {
    val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    val pullSlop = touchSlop * 1.5f
    var startX = 0f
    var startY = 0f
    var pullStartY = 0f
    var isPulling = false
    var canPullFromTop = false
    var lastFraction = 0f

    setOnTouchListener { view, event ->
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                startX = event.x
                startY = event.y
                pullStartY = event.y
                isPulling = false
                lastFraction = 0f
                canPullFromTop = WebViewPullToRefresh.canStartPull(
                    scrollY = view.scrollY,
                    isEnabled = isEnabled(),
                    pointerCount = event.pointerCount,
                    canScrollUp = view.canScrollVertically(-1),
                    innerCanScrollUp = isInnerScrollUp()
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
                    return@setOnTouchListener false
                }

                val dy = event.y - startY
                val dx = abs(event.x - startX)

                if (!isPulling) {
                    val canScrollUp = view.canScrollVertically(-1)
                    val innerScrollUp = isInnerScrollUp()
                    if (!canPullFromTop || view.scrollY > 0 || canScrollUp || innerScrollUp) {
                        canPullFromTop = false
                        return@setOnTouchListener false
                    }
                    if (WebViewPullToRefresh.shouldEngagePull(
                            canPullFromTop = canPullFromTop,
                            canScrollUp = canScrollUp,
                            innerCanScrollUp = innerScrollUp,
                            scrollY = view.scrollY,
                            dy = dy,
                            dx = dx,
                            pullSlop = pullSlop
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

