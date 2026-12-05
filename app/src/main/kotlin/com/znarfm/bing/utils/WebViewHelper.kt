package com.znarfm.bing.utils

import android.annotation.SuppressLint
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebView
import com.znarfm.bing.ui.SearchViewModel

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
