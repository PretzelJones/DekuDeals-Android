package com.pattywagon.dekudeals

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout

/**
 * One tab's web view. All tabs share the site's cookies, so one login covers them. Navigations to the
 * site's listing and game pages are rewritten to carry the chosen filters; links to other sites
 * (retailers) open in the browser.
 */
@SuppressLint("SetJavaScriptEnabled")
class SitePage(private val context: Context, val tab: SiteTab, private val pages: TabPages) {
    var url by mutableStateOf<String?>(null)
        private set
    var progress by mutableFloatStateOf(0f)
        private set
    var isLoading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var canGoBack by mutableStateOf(false)
        private set

    val web: WebView = WebView(context)
    /** The view the UI shows: the web view inside pull to refresh. */
    val root: SwipeRefreshLayout = SwipeRefreshLayout(context)
    private val scriptsAtStart: Boolean
    private var started = false

    init {
        CookieManager.getInstance().setAcceptCookie(true)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        // Needed for a fixed-width viewport (viewport.js) to be scaled to fit the screen.
        web.settings.useWideViewPort = true
        web.settings.loadWithOverviewMode = true
        web.webViewClient = Client()
        web.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, newProgress: Int) {
                progress = newProgress / 100f
            }
        }
        scriptsAtStart = PageScripts.install(context, web)
        root.addView(web)
        root.setOnRefreshListener {
            web.reload()
            root.isRefreshing = false
        }
    }

    /** Loads the tab's first page the first time the tab is shown. */
    fun start() {
        if (started) return
        started = true
        load(tab.rootUrl)
    }

    fun load(target: String) {
        error = null
        web.loadUrl(pages.redirect(target) ?: target)
    }

    fun goToRoot() = load(tab.rootUrl)

    fun reload() {
        error = null
        if (web.url == null) load(tab.rootUrl) else web.reload()
    }

    /** Reloads the page if its filters differ from the chosen ones. */
    fun applyFilters(format: Format, stores: Set<String>) {
        val current = web.url ?: return
        val updated = ListingUrl.applying(format, stores, current)
        if (updated != current) web.loadUrl(updated)
    }

    private inner class Client : WebViewClient() {
        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
            if (AdBlock.blocks(request.url.host)) AdBlock.empty() else null

        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            if (!request.isForMainFrame) return false
            val target = request.url
            if (target.scheme?.startsWith("http") == true && target.host != Config.HOST) {
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, target).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                } catch (e: Exception) {
                    return false
                }
                return true
            }
            val replacement = pages.redirect(target.toString()) ?: return false
            view.loadUrl(replacement)
            return true
        }

        override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
            isLoading = true
            error = null
        }

        override fun onPageFinished(view: WebView, url: String) {
            isLoading = false
            if (!scriptsAtStart) view.evaluateJavascript(PageScripts.source(context), null)
        }

        override fun doUpdateVisitedHistory(view: WebView, url: String, isReload: Boolean) {
            this@SitePage.url = url
            canGoBack = view.canGoBack()
            pages.followFilters(url)
        }

        override fun onReceivedError(view: WebView, request: WebResourceRequest, err: WebResourceError) {
            if (request.isForMainFrame) {
                isLoading = false
                error = err.description?.toString() ?: "Error ${err.errorCode}"
            }
        }
    }
}

/** Keeps one page per tab for the life of the app and applies filter changes to all of them. */
class TabPages(context: Context, val filters: Filters) {
    val pages: Map<SiteTab, SitePage> = SiteTab.entries.associateWith { SitePage(context, it, this) }

    fun page(tab: SiteTab) = pages.getValue(tab)

    fun redirect(url: String): String? = ListingUrl.redirect(url, filters.format, filters.stores)

    fun setFormat(format: Format) {
        filters.chooseFormat(format)
        applyAll()
    }

    fun setStores(stores: Set<String>) {
        filters.chooseStores(stores)
        applyAll()
    }

    fun toggleStore(key: String) = setStores(if (key in filters.stores) filters.stores - key else filters.stores + key)

    private fun applyAll() = pages.values.forEach { it.applyFilters(filters.format, filters.stores) }

    /** A page that carries a different filter (the site's own filters or links): the controls follow. */
    fun followFilters(url: String) {
        var changed = false
        ListingUrl.format(url)?.let { if (it != filters.format) { filters.chooseFormat(it); changed = true } }
        ListingUrl.stores(url).let { if (it.isNotEmpty() && it != filters.stores) { filters.chooseStores(it); changed = true } }
        if (changed) applyAll()
    }
}
