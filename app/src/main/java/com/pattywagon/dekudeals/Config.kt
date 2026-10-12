package com.pattywagon.dekudeals

object Config {
    const val ORIGIN = "https://www.dekudeals.com"
    const val HOST = "www.dekudeals.com"
    fun url(path: String) = ORIGIN + path
}

/** The five sections of the app. Each one is a page on the site. */
enum class SiteTab(val title: String, val path: String) {
    BROWSE("Browse", "/games"),
    SEARCH("Search", "/search"),
    WISHLIST("Wishlist", "/wishlist"),
    COLLECTION("Collection", "/collection"),
    ACCOUNT("Account", "/account");

    val rootUrl: String get() = Config.url(path)

    /** Tabs that show the format control before their first page loads. */
    val usesFormat: Boolean get() = this == BROWSE || this == SEARCH
}
