package com.pattywagon.dekudeals

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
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
import androidx.compose.ui.graphics.toArgb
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
    /** The All / Digital / Physical choice made in this tab; lists opened in it start with it. All on every launch. */
    private var chosenFormat = Format.ALL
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
    /** Whether the list may have more pages than [paging] says, and whether its last page is being looked for. */
    var morePages by mutableStateOf(false); private set
    var countingPages by mutableStateOf(false); private set
    /** How far the bars have shrunk to give the page room: 0 is full size, 1 is small. It follows the scroll. */
    var barProgress by mutableFloatStateOf(0f); private set
    /** True while the bars glide to rest (so that change is animated, and a new page's reset isn't). */
    var barSettling by mutableStateOf(false); private set
    val compact: Boolean get() = barProgress > 0.5f
    /** The Search tab's page, which has the app's own search field in the top bar. */
    var showsSearchBar = false
    /** Set when the Search tab is tapped, to put the cursor in the search field once it is on screen. */
    var wantsCursor by mutableStateOf(false)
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
        // The view is locked like an app's: no pinch or double-tap zoom.
        web.settings.setSupportZoom(false)
        web.settings.builtInZoomControls = false
        FormatUrl.restore(context.getSharedPreferences("settings", Context.MODE_PRIVATE).getStringSet("formatListPaths", emptySet()).orEmpty().toSet())
        web.settings.domStorageEnabled = true
        web.settings.setSupportMultipleWindows(false)
        // Until the site paints, show the site's background color instead of white.
        web.setBackgroundColor(Color.TRANSPARENT)
        val night = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
        view.setBackgroundColor(Theme.page(night).toArgb())
        web.addJavascriptInterface(Bridge(), "DekuBridge")
        scriptsInstalled = SiteScripts.install(context, web, app.subscriptions)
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
        web.loadUrl(FormatUrl.setting(chosenFormat, root))
    }

    // Bars

    private var touching = false
    private var touchEnded = 0L
    private var lastOffset = 0f
    private var travel = 0f
    /** Until when bars brought back by hand mid-page stay full size while the page scrolls. */
    private var heldUntil = 0L

    /**
     * Shrinks the bars as soon as the page is scrolled by hand (either way) and keeps them small until the scroll reaches
     * the top or the end of the page, which grow them back to full size.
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
        travel += abs(delta)
        // A few points of travel first, so a tap's jitter doesn't shrink them; bars brought back by hand stay a moment.
        if (travel > 12 && SystemClock.uptimeMillis() >= heldUntil) settle(1f)
    }

    private fun settle(target: Float) {
        if (target == 0f) travel = 0f
        if (barProgress == target) return
        barSettling = true
        barProgress = target
    }

    /** Brings the bars back to full size. */
    fun showBars() {
        heldUntil = SystemClock.uptimeMillis() + 1000
        settle(0f)
    }

    // Room for the bars

    @Volatile private var insets = JSONObject().put("top", 0).put("bottom", 0).toString()
    private var sentInsets = ""
    private var topBarBottom = 0f
    /** Where the page starts: the bottom edge of the top bar at full size. */
    private var pageTop = 0f
    private val settlePageTop = Runnable {
        if (barProgress == 0f && abs(pageTop - topBarBottom) > 0.5f) { pageTop = topBarBottom; fitUnderBars() }
    }
    private var bottomSafe = 0f

    /** The page runs under the top bar, whose bottom edge is [dp] from the top of the web view. */
    fun setTopInset(dp: Float) {
        if (abs(topBarBottom - dp) <= 0.5f) return
        topBarBottom = dp
        if (pageTop == 0f) pageTop = dp
        fitUnderBars()
        // The page's own room is for the full-size bar and stays put while the bar shrinks and grows: changing it lays out
        // the whole page again, which left blank areas in a fast scroll and moved the page about at its end. It changes
        // only when the full-size bar does (list controls come or go), once.
        main.removeCallbacks(settlePageTop)
        main.postDelayed(settlePageTop, 120)
    }

    /** The system navigation bar's height. */
    fun setBottomSafe(dp: Float) {
        if (abs(bottomSafe - dp) <= 0.5f) return
        bottomSafe = dp
        fitUnderBars()
    }

    /** The page starts below the top bar and ends above the floating bars (the tab bar, and the page selector on a list with pages). */
    private fun fitUnderBars() {
        val top = pageTop.roundToInt()
        val bars = if (!floatingBars) 0 else 4 + 64 + 12 + if (paging == null) 0 else 60
        val bottom = (bottomSafe + bars).roundToInt()
        insets = JSONObject().put("top", top).put("bottom", bottom).toString()
        if (insets == sentInsets) return
        sentInsets = insets
        web.evaluateJavascript(
            "(function(r){if(!r)return;r.style.setProperty('--deku-top','${top}px');r.style.setProperty('--deku-bottom','${bottom}px')})(document.documentElement)", null)
        val start = (top * density).roundToInt()
        refresh.setProgressViewOffset(false, start, start + (64 * density).roundToInt())
    }

    // Filters

    /**
     * Chooses a format for this tab and shows the list on screen in it. The new address replaces the current history
     * entry, so the format acts as a filter.
     */
    fun choose(format: Format) {
        chosenFormat = format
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
    /** The same for groups of typed values (price range, minimum score), so values in use can be changed. */
    private val fieldCache = mutableMapOf<String, ListControls.Facet>()
    private val facetOrder = mutableMapOf<String, MutableList<String>>()

    private fun knownChoices(title: String, path: String) = facetCache["$path|$title"] ?: app.seenFacets.choices(title)
    private fun knownFields(title: String, path: String) = fieldCache["$path|$title"] ?: app.seenFacets.fields(title)

    private fun path(): String = web.url?.let { Uri.parse(it).path } ?: ""

    private fun receiveControls(controls: ListControls) {
        this.controls = controls
        controlsSent = true
        // Pages of a list swapped in place change the address without a navigation.
        if (!waitingForControls) shownUrl = web.url
        val page = controls.page
        val pages = controls.pages
        changePaging(if (page != null && pages != null && pages > 1 && page >= 1) page to pages else null)
        morePages = controls.atLeast
        countingPages = false
        val path = path()
        if (controls.takesFormat && FormatUrl.learn(path)) {
            context.getSharedPreferences("settings", Context.MODE_PRIVATE).edit().putStringSet("formatListPaths", FormatUrl.learned).apply()
        }
        mergeChoices()
        // The plain games list has every choice; the others (and filtered ones) only add to them.
        app.seenFacets.note(controls.facets, replacing = path == "/games" && controls.chips.isEmpty())
        for (facet in controls.facets) {
            val order = facetOrder.getOrPut(path) { mutableListOf() }
            if (facet.title !in order) order.add(facet.title)
            if (facet.form >= 0) fieldCache["$path|${facet.title}"] = facet
            else if (facet.items.isNotEmpty()) facetCache["$path|${facet.title}"] = facet
        }
    }

    private fun changePaging(value: Pair<Int, Int>?) {
        if (paging == value) return
        paging = value
        fitUnderBars()
    }

    /** The groups with typed values: those on the page, and those in use (which the site leaves out). */
    val fieldFacets: List<ListControls.Facet>
        get() {
            val controls = controls ?: return emptyList()
            val path = path()
            val present = controls.facets.filter { it.form >= 0 }
            val used = controls.chips.mapNotNull { knownFields(it.label, path) }
            return present + used.filter { facet -> present.none { it.title == facet.title } }
        }

    /** The groups of choices to offer: those on the page, and those with a choice already in use. */
    val facetRows: List<Pair<ListControls.Facet, ListControls.Chip?>>
        get() {
            val controls = controls ?: return emptyList()
            val path = path()
            val rows = mutableListOf<Pair<ListControls.Facet, ListControls.Chip?>>()
            val seen = mutableSetOf<String>()
            val hidden = hiddenFacets
            for (title in facetOrder[path].orEmpty()) {
                if (title in hidden) continue
                val chip = controls.chips.firstOrNull { it.label == title }
                val cached = facetCache["$path|$title"]
                val present = controls.facets.firstOrNull { it.title == title }
                val inUse = knownChoices(title, path) ?: knownFields(title, path)
                if (chip != null && inUse != null) { rows.add(inUse to chip); seen.add(title) }
                else if (present != null) { rows.add(present to null); seen.add(title) }
                // In use without the site showing it (or a choice for it): still offered, so it can be changed.
                else if (cached != null) { rows.add(cached to null); seen.add(title) }
            }
            for (facet in controls.facets) if (facet.title !in seen && facet.title !in hidden) rows.add(facet to null)
            for (chip in controls.chips) {
                if (chip.label in seen || chip.label in hidden) continue
                val known = knownChoices(chip.label, path) ?: knownFields(chip.label, path) ?: continue
                rows.add(known to chip)
                seen.add(chip.label)
            }
            return FilterOrder.arranged(rows) { it.first.title }
        }

    /** Looks for the last page of a list merged from several (the controls are sent again once it is found). */
    fun countPages() {
        countingPages = true
        web.evaluateJavascript("window.dekuCountPages && window.dekuCountPages()", null)
    }

    /** Opens another page of the list on screen: at once if the page has it already (see `dekuGoTo`), else by loading it. */
    fun goToPage(number: Int) {
        val current = web.url ?: return
        // A list still coasting from a flick would carry the new page down with it.
        stopScrolling()
        web.evaluateJavascript("!!(window.dekuGoTo && window.dekuGoTo($number))") { shown ->
            if (shown == "true") holdAtTop(SystemClock.uptimeMillis())
            else {
                startsAtTop = true
                load(FormatUrl.settingItem(current, "page", number.toString()))
            }
        }
    }

    /** Set while another page of a list is loading, which starts at its top even if the old one is flicked meanwhile. */
    private var startsAtTop = false

    /**
     * The last of a flick can still arrive after the new page shows, and a page full of pictures can take a second to move:
     * brings it to its top until it has stayed there a moment ([atTop] is when it got there), or until it's touched.
     */
    private fun holdAtTop(since: Long, atTop: Long = 0) {
        val now = SystemClock.uptimeMillis()
        if (touching || touchEnded > since || now - since > 4000) return
        val moved = web.scrollY > 0
        if (moved) {
            stopScrolling()
            web.evaluateJavascript("window.scrollTo(0, 0)", null)
        } else if (atTop > 0 && now - atTop > 500) return
        main.postDelayed({ holdAtTop(since, if (moved) 0 else if (atTop > 0) atTop else now) }, 50)
    }

    /** Stops a flick the way a finger does: by touching the page. The touch is called off at once, so nothing is tapped. */
    private fun stopScrolling() {
        val now = SystemClock.uptimeMillis()
        for (action in intArrayOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_CANCEL)) {
            val touch = MotionEvent.obtain(now, now, action, web.width / 2f, web.height / 2f, 0)
            touch.source = android.view.InputDevice.SOURCE_TOUCHSCREEN
            web.onTouchEvent(touch)
            touch.recycle()
        }
    }

    /** Sets one filter to a value, replacing whatever it was before (and the typed values of the same group, [fields]). */
    fun setFilter(key: String, value: String, fields: List<String> = emptyList()) {
        val current = web.url ?: return
        replace(FormatUrl.settingItems(current, fields.toSet() + key, listOf(key to value)))
    }

    /** Choices made together on a list, by filter: the site's own filter has the first, and the others' lists are merged in. */
    private var chosenSets by mutableStateOf<Map<String, Pair<String, List<String>>>>(emptyMap())

    /** The values chosen for a filter on the list on screen, in the site's order. */
    fun values(key: String): List<String> {
        val current = url ?: return emptyList()
        val first = FormatUrl.value(key, current) ?: return emptyList()
        val set = chosenSets[key]
        return if (set != null && set.first == Uri.parse(current).path && set.second.firstOrNull() == first) set.second else listOf(first)
    }

    val platforms: List<String> get() = values(PLATFORM_KEY)

    /** Chooses several values for a filter at once (none clears it). */
    fun setValues(values: List<String>, key: String) {
        val current = web.url ?: return
        val path = Uri.parse(current).path ?: ""
        if (key == STORE_KEY) pickedStore = values.firstOrNull()?.let { path to it }
        chosenSets = if (values.size > 1) chosenSets + (key to (path to values)) else chosenSets - key
        replace(if (values.isEmpty()) FormatUrl.removingItem(current, key) else FormatUrl.settingItem(current, key, values[0]))
    }

    /** The store last picked in the filter sheet, and the list it was picked on. */
    private var pickedStore by mutableStateOf<Pair<String, String>?>(null)

    /**
     * The Store filter has no place on a store's own sales, unless the store was picked in the filter sheet (it must
     * then stay there to be changed or removed) or several are.
     */
    val hiddenFacets: Set<String>
        get() {
            val stores = values(STORE_KEY)
            if (controls?.storeSale != true || stores.size > 1) return emptySet()
            val picked = pickedStore
            if (picked != null && picked.first == url?.let { Uri.parse(it).path } && listOf(picked.second) == stores) return emptySet()
            return setOf("Store")
        }

    /** The choices in use that the filter sheet shows. */
    val chips: List<ListControls.Chip>
        get() { val hidden = hiddenFacets; return controls?.chips.orEmpty().filter { it.label !in hidden } }

    /** Merges the lists of the other chosen combinations (platforms × stores × genres) into the page, if there are any. */
    private fun mergeChoices() {
        var variants: List<Map<String, String>> = listOf(emptyMap())
        for (key in MULTI_KEYS.values) {
            val chosen = values(key)
            if (chosen.size <= 1) continue
            variants = variants.flatMap { v -> chosen.map { v + (key to it) } }
        }
        val firsts = MULTI_KEYS.values.mapNotNull { key -> values(key).firstOrNull()?.let { key to it } }.toMap()
        val extra = variants.filter { v -> v.isNotEmpty() && !v.all { firsts[it.key] == it.value } }
        if (extra.isEmpty()) return
        val json = JSONArray(extra.map { v -> org.json.JSONObject(v.toSortedMap() as Map<*, *>) })
        web.evaluateJavascript("window.dekuMerge && window.dekuMerge($json)", null)
    }

    /** A link from the sort or filter sheets. The filter sheet stays open for the next change; the sort sheet closes. */
    fun go(href: String, closing: Boolean = false) {
        if (closing) panel = null
        replace(FormatUrl.link(href))
    }

    /** Typed values for a group (price range, minimum rating), in place of whatever the group was set to. */
    fun setFields(facet: ListControls.Facet, values: Map<String, String>) {
        val current = web.url ?: return
        val names = facet.fields.map { it.name }
        val choices = knownChoices(facet.title, path())?.items.orEmpty().mapNotNull { it.key }
        val typed = names.mapNotNull { name -> values[name]?.trim()?.takeIf { it.isNotEmpty() }?.let { name to it } }
        replace(FormatUrl.settingItems(current, (names + choices).toSet(), typed))
    }

    /** The typed values in use for a group, from the list's address. */
    fun fieldValues(facet: ListControls.Facet): Map<String, String> {
        val current = url ?: return emptyMap()
        return facet.fields.mapNotNull { field -> FormatUrl.value(field.name, current)?.let { field.name to it } }.toMap()
    }

    /** The same list (and search) with no filters. A store's own sales stay with that store. */
    fun clearFilters() {
        val current = web.url ?: return
        val keeping = if ("Store" in hiddenFacets) setOf(STORE_KEY) else emptySet()
        chosenFormat = Format.ALL
        chosenSets = emptyMap()
        replace(FormatUrl.clearingFilters(current, keeping))
    }

    // Saved filters

    /** The console maker's store whose own sales the list is, unless that store was picked in the filter sheet. */
    private val saleStore: String?
        get() {
            val current = url ?: return null
            val path = Uri.parse(current).path ?: ""
            SavedFilter.storeOfPath(path)?.let { return it }
            val store = values(STORE_KEY).singleOrNull() ?: return null
            return store.takeIf {
                it in SavedFilter.ownStores && FormatUrl.value("filter[discount]", current) == "discounted" && pickedStore != path to it
            }
        }

    /** Every filter in use on the list (the store of a store's own sales is the list itself, not a filter). */
    val filtersInUse: Map<String, List<String>>
        get() {
            val current = url ?: return emptyMap()
            val found = FormatUrl.filters(current).mapValues { (key, value) -> if (key in MULTI_KEYS.values) values(key) else listOf(value) }
            return if (saleStore != null) found - STORE_KEY else found
        }

    /** The sort chosen for the list; null for the list's own. */
    val chosenSort: String? get() = url?.let { FormatUrl.value("sort", it) }

    /** Whether the list shows what a saved filter chooses, its sort aside. */
    fun shows(saved: SavedFilter): Boolean {
        val filters = saved.fitted(saleStore)
        return filters.isNotEmpty() && SavedFilter.same(filters, filtersInUse)
    }

    fun hasSortOf(saved: SavedFilter): Boolean {
        val sort = saved.sort ?: return true
        val own = controls?.sorts?.firstOrNull { it.active }?.let { FormatUrl.value("sort", FormatUrl.link(it.href)) }
        return sort == (chosenSort ?: own)
    }

    /** Puts a saved filter in place of the list's filters. */
    fun apply(saved: SavedFilter) {
        val current = web.url ?: return
        val store = saleStore
        val filters = saved.fitted(store)
        val base = FormatUrl.clearingFilters(current, if (store == null) emptySet() else setOf(STORE_KEY))
        chosenFormat = Format.of(filters[FormatUrl.LIST_PARAMETER]?.firstOrNull()) ?: Format.ALL
        remember(filters, Uri.parse(current).path ?: "")
        replace(adding(filters, saved.sort, base))
    }

    /** Opens a list from the Browse menu, starting with the default filter if there is one. */
    fun openFromMenu(target: String, then: (() -> Unit)? = null) {
        val (found, sort) = app.savedFilters.standard?.opening(target) ?: return open(target, then)
        // A format chosen in this tab goes on being used.
        val filters = if (chosenFormat != Format.ALL) found - FormatUrl.LIST_PARAMETER else found
        remember(filters, Uri.parse(target).path ?: "")
        open(adding(filters, sort, target), then)
    }

    private fun adding(filters: Map<String, List<String>>, sort: String?, address: String): String {
        val items = filters.toSortedMap().mapNotNull { (key, values) -> values.firstOrNull()?.let { key to it } } +
            listOfNotNull(sort?.let { "sort" to it })
        return FormatUrl.settingItems(address, items.map { it.first }.toSet(), items)
    }

    /** Notes the choices of the groups that take several, which the list's address has only the first of. */
    private fun remember(filters: Map<String, List<String>>, path: String) {
        chosenSets = MULTI_KEYS.values.mapNotNull { key -> filters[key]?.takeIf { it.size > 1 }?.let { key to (path to it) } }.toMap()
        pickedStore = filters[STORE_KEY]?.firstOrNull()?.let { path to it }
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
        load(FormatUrl.opening(target, chosenFormat))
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
    fun goToRoot() = load(FormatUrl.setting(chosenFormat, root))

    fun reload() {
        problem = null
        if (web.url == null) web.loadUrl(FormatUrl.setting(chosenFormat, root)) else web.reload()
    }

    fun goBack() {
        // The web view's own back skips list pages opened by the app's page buttons, as they weren't tapped in the page.
        if (cameFromSameList()) web.evaluateJavascript("history.back()", null)
        else if (web.canGoBack()) web.goBack()
    }

    /** Whether the page before this one is another page of the same list. */
    private fun cameFromSameList(): Boolean {
        val history = web.copyBackForwardList()
        val before = history.getItemAtIndex(history.currentIndex - 1)?.url ?: return false
        val now = history.currentItem?.url ?: return false
        return FormatUrl.isList(now) && now != before &&
            FormatUrl.settingItem(now, "page", "1") == FormatUrl.settingItem(before, "page", "1")
    }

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
        val settle = if ((controls != null) != coveredHadControls) 450L else 0L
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
        if (startsAtTop) { startsAtTop = false; holdAtTop(SystemClock.uptimeMillis()) }
        shownUrl = address
        waitingForPage = true
        // The new page shows after a few seconds at most, ready or not.
        main.removeCallbacks(revealLater)
        main.postDelayed(revealLater, 3000)
        controlsSent = false
        countingPages = false
        waitingForControls = true
        problem = null
        rowMissing = false
        barSettling = false
        barProgress = 0f
        lastOffset = 0f
        travel = 0f
        heldUntil = 0L
        // The new page has no insets yet.
        sentInsets = ""
        fitUnderBars()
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
            val inherited = if (FormatUrl.isItem(address)) FormatUrl.format(shownUrl) ?: Format.ALL else chosenFormat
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
            canGoBack = view.canGoBack() || cameFromSameList()
            if (!scriptsInstalled) view.evaluateJavascript(SiteScripts.source(context, app.subscriptions), null)
            // Once more, in case the page wasn't there yet when they were sent.
            sentInsets = ""
            fitUnderBars()
            reveal()
            pageBuilt()
            view.evaluateJavascript("window.dekuSendControls && window.dekuSendControls()", null)
            view.evaluateJavascript("!!document.getElementById('deku-controls')") { result ->
                rowMissing = result != "true" && FormatUrl.isList(view.url ?: "")
            }
        }

        override fun doUpdateVisitedHistory(view: WebView, address: String, isReload: Boolean) {
            url = address
            canGoBack = view.canGoBack() || cameFromSameList()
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
            "gamepass" -> {
                val titles = try { JSONArray(body).let { a -> (0 until a.length()).map { a.optString(it) } } } catch (e: Exception) { return }
                thread {
                    val found = JSONObject(app.gamePass.labels(titles) as Map<*, *>)
                    main.post { web.evaluateJavascript("window.dekuGamePass && window.dekuGamePass(${JSONArray(titles)}, $found)", null) }
                }
            }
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

const val PLATFORM_KEY = "filter[platform]"
const val STORE_KEY = "filter[store]"
const val GENRE_KEY = "filter[genre]"
/** The groups that take several choices at once, and their filters. */
val MULTI_KEYS = mapOf("Platform" to PLATFORM_KEY, "Store" to STORE_KEY, "Genre" to GENRE_KEY)
