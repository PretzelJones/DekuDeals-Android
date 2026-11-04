package com.pattywagon.dekudeals

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import org.json.JSONArray
import org.json.JSONObject
import kotlin.concurrent.thread
import kotlin.math.abs
import kotlin.math.roundToInt

/** One tab's web view on dekudeals.com (port of WebPage.swift; keep in step), and what the bars show for it. */
@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
class SitePage(
    private val context: Context,
    val root: String,
    private val app: AppState,
    /** False for a page with no floating bars over it (the account sheet's). */
    private val floatingBars: Boolean = true,
) {
    /** The page on screen. */
    var url by mutableStateOf<String?>(null); private set
    var progress by mutableFloatStateOf(0f); private set
    var loading by mutableStateOf(false); private set
    var problem by mutableStateOf<String?>(null)
    var canGoBack by mutableStateOf(false); private set
    /** The page's sort and filter options (list pages only) and the sheet its buttons asked for. */
    var controls by mutableStateOf<ListControls?>(null); private set
    var panel by mutableStateOf<ControlPanel?>(null)
    /** True when a list page turned out to have no row of list controls (and so no format button of its own). */
    var rowMissing by mutableStateOf(false); private set
    /** The list's page and page count, while the page on screen is a list with more than one page. */
    var paging by mutableStateOf<Pair<Int, Int>?>(null); private set
    /** How far the bars have shrunk to give the page room: 0 is full size, 1 is small. It follows the scroll. */
    var barProgress by mutableFloatStateOf(0f); private set
    /** True while the bars glide to rest (so that change is animated, and a new page's reset isn't). */
    var barSettling by mutableStateOf(false); private set
    val compact: Boolean get() = barProgress > 0.5f
    /** The Search tab's page, which has the app's own search field in the top bar. */
    var showsSearchBar = false
    /** Bumped when the Search tab is tapped, to put the cursor in the search field. */
    var searchRequest by mutableIntStateOf(0)
    /** Whether the search field has the cursor, and what is typed in it (the recent searches follow it). */
    var searchFocused by mutableStateOf(false)
    var searchDraft by mutableStateOf("")
    /** Bumped when a recent search is sent to the field to be changed (its text is [searchDraft]). */
    var searchPrefill by mutableIntStateOf(0)

    val web = WebView(context)
    private val refresh = SwipeRefreshLayout(context)
    private val cover = ImageView(context)
    /** The web view under pull to refresh, with the picture of the old page on top while a new one loads. */
    val view = FrameLayout(context)

    private val main = Handler(Looper.getMainLooper())
    private val density = context.resources.displayMetrics.density
    private val scriptsInstalled: Boolean
    private var started = false

    init {
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, true)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.settings.setSupportMultipleWindows(false)
        // Until the site paints, show the app's own background instead of white.
        web.setBackgroundColor(Color.TRANSPARENT)
        web.addJavascriptInterface(Bridge(), "DekuBridge")
        scriptsInstalled = SiteScripts.install(context, web)
        web.webViewClient = Client()
        web.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, newProgress: Int) { progress = newProgress / 100f }
        }
        web.setOnScrollChangeListener { _, _, _, _, _ -> scrolled() }
        web.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> touching = true
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { touching = false; touchEnded = SystemClock.uptimeMillis() }
            }
            false
        }
        refresh.addView(web, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        refresh.setColorSchemeColors(0xFF1CA8D9.toInt())
        refresh.setOnRefreshListener {
            reload()
            main.postDelayed({ refresh.isRefreshing = false }, 600)
        }
        cover.scaleType = ImageView.ScaleType.FIT_XY
        cover.visibility = View.GONE
        view.addView(refresh, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        view.addView(cover, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
    }

    /** Loads the first page the first time the page is shown. */
    fun start() {
        if (started) return
        started = true
        web.loadUrl(FormatUrl.setting(app.format, root))
    }

    // Bars

    private var touching = false
    private var touchEnded = 0L
    private var lastOffset = 0f
    private var travel = 0f
    private var pendingTarget: Float? = null
    private var settleTask: Runnable? = null

    /**
     * Shrinks the bars when the page is scrolled down by hand a short way and grows them when it is scrolled up, after a
     * short pause. The top and the end of the page always show them in full.
     */
    private fun scrolled() {
        val y = web.scrollY / density
        val end = web.contentHeight - web.height / density
        val byUser = touching || SystemClock.uptimeMillis() - touchEnded < 1500
        val delta = y - lastOffset
        lastOffset = y
        if (y < 40 || y > end - 40) { travel = 0f; settle(0f); return }
        // A jump of many points is the page being moved (a new page, the bars changing size), not a finger.
        if (!byUser || delta == 0f || abs(delta) >= 60) return
        if ((delta > 0) != (travel > 0)) { travel = 0f; pendingTarget = null; settleTask?.let(main::removeCallbacks) }
        travel += delta
        val target = when { travel > 40 -> 1f; travel < -40 -> 0f; else -> return }
        // The bars wait a moment before they move: a scroll that turns back in the meantime leaves them as they are.
        if (target == barProgress || target == pendingTarget) return
        pendingTarget = target
        settleTask?.let(main::removeCallbacks)
        settleTask = Runnable { pendingTarget = null; settle(target) }.also { main.postDelayed(it, 350) }
    }

    private fun settle(target: Float) {
        settleTask?.let(main::removeCallbacks)
        pendingTarget = null
        if (barProgress == target) return
        barSettling = true
        barProgress = target
    }

    /** Brings the bars back to full size. */
    fun showBars() = settle(0f)

    // Room for the bars

    @Volatile private var insets = JSONObject().put("top", 0).put("bottom", 0).toString()
    private var topBarBottom = 0f
    private var bottomSafe = 0f

    /** The page runs under the top bar, whose bottom edge is [dp] from the top of the web view. */
    fun setTopInset(dp: Float) {
        if (abs(topBarBottom - dp) <= 0.5f) return
        topBarBottom = dp
        fitUnderBars()
    }

    /** The system navigation bar's height. */
    fun setBottomSafe(dp: Float) {
        if (abs(bottomSafe - dp) <= 0.5f) return
        bottomSafe = dp
        fitUnderBars()
    }

    /** The page starts below the top bar and ends above the floating bars (the tab bar, and the page selector on a list with pages). */
    private fun fitUnderBars() {
        val top = topBarBottom.roundToInt()
        val bars = if (!floatingBars) 0 else 4 + 64 + 12 + if (paging == null) 0 else 60
        val bottom = (bottomSafe + bars).roundToInt()
        insets = JSONObject().put("top", top).put("bottom", bottom).toString()
        web.evaluateJavascript(
            "document.documentElement.style.setProperty('--deku-top','${top}px');" +
                "document.documentElement.style.setProperty('--deku-bottom','${bottom}px')", null)
        val start = (top * density).roundToInt()
        refresh.setProgressViewOffset(false, start, start + (64 * density).roundToInt())
    }

    // Filters

    /**
     * Shows the page in the chosen format, if it takes one and isn't already in it. The new address replaces the
     * current history entry, so the format acts as a filter.
     */
    fun apply(format: Format) {
        cleared?.let { cleared = null; replace(it); return }
        val current = web.url ?: return
        val shown = FormatUrl.format(current) ?: return
        if (!FormatUrl.isList(current) || shown == format) return
        replace(FormatUrl.setting(format, current))
    }

    /** Loads an address in place of the current history entry, so a changed filter or sort doesn't add a step to go back through. */
    fun replace(target: String) {
        prepareCover()
        web.evaluateJavascript("location.replace(${JSONArray().put(target)}[0])", null)
    }

    /** Every group of choices seen on a list (by page and title), in the order seen, so the sheet can offer a group in use again. */
    private val facetCache = mutableMapOf<String, ListControls.Facet>()
    private val facetOrder = mutableMapOf<String, MutableList<String>>()

    private fun path(): String = web.url?.let { Uri.parse(it).path } ?: ""

    private fun receiveControls(controls: ListControls) {
        this.controls = controls
        controlsSent = true
        val page = controls.page
        val pages = controls.pages
        changePaging(if (page != null && pages != null && pages > 1 && page >= 1) page to pages else null)
        val path = path()
        for (facet in controls.facets) {
            if (facet.form >= 0 || facet.items.isEmpty()) continue
            if (facetCache["$path|${facet.title}"] == null) facetOrder.getOrPut(path) { mutableListOf() }.add(facet.title)
            facetCache["$path|${facet.title}"] = facet
        }
    }

    private fun changePaging(value: Pair<Int, Int>?) {
        if (paging == value) return
        paging = value
        fitUnderBars()
    }

    /** The groups of choices to offer: those on the page, and those with a choice already in use. */
    val facetRows: List<Pair<ListControls.Facet, ListControls.Chip?>>
        get() {
            val controls = controls ?: return emptyList()
            val path = path()
            val rows = mutableListOf<Pair<ListControls.Facet, ListControls.Chip?>>()
            val seen = mutableSetOf<String>()
            for (title in facetOrder[path].orEmpty()) {
                val chip = controls.chips.firstOrNull { it.label == title }
                val cached = facetCache["$path|$title"]
                val present = controls.facets.firstOrNull { it.title == title }
                if (chip != null && cached != null) { rows.add(cached to chip); seen.add(title) }
                else if (present != null) { rows.add(present to null); seen.add(title) }
            }
            for (facet in controls.facets) if (facet.title !in seen) rows.add(facet to null)
            // After Platform (and the sheet's Format): Genre, Critic score, then Price.
            var anchor = rows.indexOfFirst { it.first.title == "Platform" }
            for (title in listOf("Genre", "Critic score", "Price")) {
                val index = rows.indexOfFirst { it.first.title == title }
                if (index < 0) continue
                val row = rows.removeAt(index)
                if (index < anchor) anchor -= 1
                anchor += 1
                rows.add(anchor, row)
            }
            return rows
        }

    /** Opens another page of the list on screen. */
    fun goToPage(number: Int) {
        val current = web.url ?: return
        load(FormatUrl.settingItem(current, "page", number.toString()))
    }

    /** Sets one filter to a value, replacing whatever it was before. */
    fun setFilter(key: String, value: String) {
        val current = web.url ?: return
        replace(FormatUrl.settingItem(current, key, value))
    }

    /** A link from the sort or filter sheets. The filter sheet stays open for the next change; the sort sheet closes. */
    fun go(href: String, closing: Boolean = false) {
        if (closing) panel = null
        replace(href)
    }

    /** Typed values for a field facet (price range, minimum rating), sent as the site's own form would. */
    fun applyForm(index: Int, values: Map<String, String>) {
        prepareCover()
        web.evaluateJavascript("window.dekuApplyForm && window.dekuApplyForm($index, ${JSONObject(values as Map<*, *>)})", null)
    }

    /** The bare list to load once the format, cleared with the other filters, goes back to All. */
    private var cleared: String? = null

    /** The same list with no filters. */
    fun clearFilters() {
        val current = web.url ?: return
        val bare = FormatUrl.withoutQuery(current)
        // A format in use goes back to All with the rest; the change of format then loads the bare list.
        if (app.format != Format.ALL) { cleared = bare; app.format = Format.ALL } else replace(bare)
    }

    // Loading

    private var opening: (() -> Unit)? = null
    private var openingCommitted = false

    /** Loads a page on the site in the chosen format. [then] runs once the new page is on screen (or failed, or after a few seconds). */
    fun open(target: String, then: (() -> Unit)? = null) {
        finishOpening()
        if (then != null) {
            opening = then
            openingCommitted = false
            main.postDelayed({ if (opening === then) finishOpening() }, 8000)
        }
        load(FormatUrl.setting(app.format, target))
    }

    private fun finishOpening() {
        val done = opening
        opening = null
        done?.invoke()
    }

    private fun load(target: String) {
        problem = null
        prepareCover()
        web.loadUrl(target)
    }

    /** The site's results for a search typed in the app's search field. */
    fun search(text: String) {
        app.searchHistory.add(text)
        open(Config.url("/search?q=") + java.net.URLEncoder.encode(text, "UTF-8"))
    }

    /** What the page on screen searched for (a results page's `q`), "" on the search page itself, null elsewhere. */
    val searchQuery: String?
        get() {
            val address = url ?: return null
            val path = Uri.parse(address).path
            if (path == "/mobile/search") return ""
            if (path != "/search") return null
            return FormatUrl.value("q", address) ?: ""
        }

    /** Back to the first page. */
    fun goToRoot() = load(FormatUrl.setting(app.format, root))

    fun reload() {
        problem = null
        if (web.url == null) web.loadUrl(FormatUrl.setting(app.format, root)) else web.reload()
    }

    fun goBack() { if (web.canGoBack()) web.goBack() }

    // The cross-fade between pages

    private var shownUrl: String? = null
    private var covered = false
    private var waitingForPage = false
    private var controlsSent = false
    private var waitingForControls = false
    private var coveredHadControls = false
    private val revealLater = Runnable { reveal() }
    private val dropLater = Runnable { dropCover() }

    /**
     * While a new page loads, a picture of the old one stays on top; once the new page has drawn itself (or after a few
     * seconds) the picture fades away, so the change is one cross-fade with no blank or half-built page in between.
     * Going back and forward, and reloading, show the page directly.
     */
    private fun prepareCover() {
        if (covered || shownUrl == null || refresh.width == 0 || refresh.height == 0) return
        val picture = try {
            Bitmap.createBitmap(refresh.width, refresh.height, Bitmap.Config.ARGB_8888).also { refresh.draw(Canvas(it)) }
        } catch (e: Throwable) {
            return
        }
        cover.animate().cancel()
        cover.setImageBitmap(picture)
        cover.alpha = 1f
        cover.visibility = View.VISIBLE
        covered = true
        coveredHadControls = controls != null
        // A navigation that never gets going (cancelled, or turned into a download) doesn't leave the picture up.
        main.removeCallbacks(dropLater)
        main.postDelayed(dropLater, 12000)
    }

    private fun reveal() {
        main.removeCallbacks(revealLater)
        if (!waitingForPage && !covered) return
        waitingForPage = false
        if (openingCommitted) finishOpening()
        if (!covered) return
        covered = false
        main.removeCallbacks(dropLater)
        // When the top bar's row of list controls changes, the page moves to make room; that happens under the picture.
        val settle = if ((controls != null) != coveredHadControls) 300L else 0L
        cover.animate().alpha(0f).setStartDelay(settle).setDuration(250).withEndAction {
            if (!covered) { cover.visibility = View.GONE; cover.setImageDrawable(null) }
        }.start()
    }

    /** A page that sent no list controls once it's all in has none (the old page's stay until then, so the row doesn't flicker). */
    private fun pageBuilt() {
        if (waitingForControls && !controlsSent) { controls = null; changePaging(null) }
        waitingForControls = false
    }

    private fun dropCover() {
        main.removeCallbacks(revealLater)
        main.removeCallbacks(dropLater)
        cover.animate().cancel()
        cover.visibility = View.GONE
        cover.setImageDrawable(null)
        covered = false
    }

    /** The new page has replaced the old one (WebView reports this as the page starting). */
    private fun committed(address: String) {
        if (opening != null) openingCommitted = true
        shownUrl = address
        waitingForPage = true
        // The new page shows after a few seconds at most, ready or not.
        main.removeCallbacks(revealLater)
        main.postDelayed(revealLater, 3000)
        controlsSent = false
        waitingForControls = true
        problem = null
        rowMissing = false
        settleTask?.let(main::removeCallbacks)
        pendingTarget = null
        barSettling = false
        barProgress = 0f
        lastOffset = 0f
        travel = 0f
        fitUnderBars()
        // The choice follows a format chosen on a list by the site itself. A game's page keeps the format it was opened with.
        if (FormatUrl.isList(address)) FormatUrl.format(address)?.let { if (it != app.format) app.format = it }
    }

    private inner class Client : WebViewClient() {
        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
            if (AdBlock.blocks(request.url.host)) AdBlock.empty() else null

        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            val target = request.url
            // GameFly links that are tapped open in GameFly; GameFly pages loading on their own (in an ad's frame) are stopped.
            if (GameFly.isGameFly(target)) {
                if (request.isForMainFrame && request.hasGesture()) GameFly.open(context, target)
                return true
            }
            if (!request.isForMainFrame) return false
            val http = target.scheme == "http" || target.scheme == "https"
            if (!http || !Config.isSite(target.host)) {
                // Retailers and other sites open in the browser.
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, target).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                } catch (e: Exception) {
                }
                return true
            }
            val address = target.toString()
            // A list with no format of its own gets the chosen one; a game's page gets the format of the page it was
            // opened from (All from a page without one).
            val inherited = if (FormatUrl.isItem(address)) FormatUrl.format(shownUrl) ?: Format.ALL else app.format
            FormatUrl.redirect(address, inherited)?.let { replacement ->
                prepareCover()
                view.loadUrl(replacement)
                return true
            }
            if (address != shownUrl) prepareCover()
            return false
        }

        override fun onPageStarted(view: WebView, address: String, favicon: Bitmap?) {
            loading = true
            committed(address)
        }

        override fun onPageFinished(view: WebView, address: String) {
            loading = false
            canGoBack = view.canGoBack()
            if (!scriptsInstalled) view.evaluateJavascript(SiteScripts.source(context), null)
            reveal()
            pageBuilt()
            view.evaluateJavascript("window.dekuSendControls && window.dekuSendControls()", null)
            view.evaluateJavascript("!!document.getElementById('deku-controls')") { result ->
                rowMissing = result != "true" && FormatUrl.isList(view.url ?: "")
            }
        }

        override fun doUpdateVisitedHistory(view: WebView, address: String, isReload: Boolean) {
            url = address
            canGoBack = view.canGoBack()
        }

        override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
            if (!request.isForMainFrame) return
            finishOpening()
            dropCover()
            val text = error.description?.toString() ?: "Error ${error.errorCode}"
            // Cancelled on purpose (a redirect to the filtered page, a link opened elsewhere).
            if ("ERR_ABORTED" in text) return
            loading = false
            problem = text
        }

        override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
            problem = "The page stopped working. Restart the app."
            return true
        }
    }

    /** The page scripts' messages (SiteScripts' bridge stands in for WebKit's message handlers). */
    private inner class Bridge {
        @JavascriptInterface
        fun post(name: String, body: String) {
            main.post { received(name, body) }
        }

        /** The room for the bars, for a new page to set at once (before the app gets to it). */
        @JavascriptInterface
        fun insets(): String = insets
    }

    private fun received(name: String, body: String) {
        when (name) {
            "ready" -> if (body == "2") pageBuilt() else reveal()
            "menu" -> SiteMenu.parse(body)?.let { app.menu = it }
            "listControls" -> ListControls.parse(body)?.let(::receiveControls)
            "listPanel" -> panel = ControlPanel.entries.firstOrNull { it.name.equals(body, ignoreCase = true) }
            "gamefly" -> {
                val ask = try { JSONObject(body) } catch (e: Exception) { return }
                val title = ask.optString("title")
                val platforms = ask.optJSONArray("platforms")?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty()
                val shown = web.url
                thread {
                    val rows = app.gameFly.rows(title, platforms)
                    if (rows.isEmpty()) return@thread
                    val list = JSONArray(rows.map { it.json() })
                    main.post { if (web.url == shown) web.evaluateJavascript("window.dekuGameFly && window.dekuGameFly($list)", null) }
                }
            }
        }
    }
}
