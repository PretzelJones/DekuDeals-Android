package com.pattywagon.dekudeals

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** What every tab shares: the site's menus, GameFly, and one page per tab, made the first time it's opened. */
class AppState(private val context: Context) {
    /** The site's header menus, from the last page any tab loaded (they include the signed-in user's lists). */
    var menu by mutableStateOf<SiteMenu?>(null)
    val plan = GameFlyPlan(context)
    val gameFly = GameFlyCache(plan)
    val subscriptions = Subscriptions(context)
    val gamePass = GamePass(context, subscriptions)
    val searchHistory = SearchHistory(context)
    val genreSets = GenreSets(context)
    val savedFilters = SavedFilters(context)
    val seenFacets = SeenFacets(context)
    val profilePicture = ProfilePicture(context)

    private val pages = mutableMapOf<SiteTab, SitePage>()

    fun page(tab: SiteTab): SitePage = pages.getOrPut(tab) {
        SitePage(context, tab.rootUrl, this).also { it.showsSearchBar = tab == SiteTab.SEARCH }
    }

    /** The account pages, in a web view of their own (shown in a sheet) so no tab loses its place to them. */
    private val account = lazy { SitePage(context, Config.url("/account"), this, floatingBars = false) }
    val accountPage: SitePage by account

    /** A subscription switch changed: every open page follows. */
    fun subscriptionsChanged() {
        pages.values.forEach { it.web.evaluateJavascript(subscriptions.script, null) }
        if (account.isInitialized()) accountPage.web.evaluateJavascript(subscriptions.script, null)
    }
}
