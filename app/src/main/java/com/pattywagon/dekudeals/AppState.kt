package com.pattywagon.dekudeals

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** What every tab shares: the format choice, the site's menus, GameFly, and one page per tab, made the first time it's opened. */
class AppState(private val context: Context) {
    /** The All / Digital / Physical choice, shared by every tab. It starts at All on every launch. */
    var format by mutableStateOf(Format.ALL)
    /** The site's header menus, from the last page any tab loaded (they include the signed-in user's lists). */
    var menu by mutableStateOf<SiteMenu?>(null)
    val plan = GameFlyPlan(context)
    val gameFly = GameFlyCache(plan)
    val searchHistory = SearchHistory(context)
    val profilePicture = ProfilePicture(context)

    private val pages = mutableMapOf<SiteTab, SitePage>()

    fun page(tab: SiteTab): SitePage = pages.getOrPut(tab) {
        SitePage(context, tab.rootUrl, this).also { it.showsSearchBar = tab == SiteTab.SEARCH }
    }

    /** The account pages, in a web view of their own (shown in a sheet) so no tab loses its place to them. */
    val accountPage: SitePage by lazy { SitePage(context, Config.url("/account"), this, floatingBars = false) }
}
