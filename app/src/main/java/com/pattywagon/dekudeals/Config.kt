package com.pattywagon.dekudeals

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Search
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

object Config {
    const val ORIGIN = "https://www.dekudeals.com"
    fun url(path: String) = ORIGIN + path

    /** A dekudeals.com address. */
    fun isSite(host: String?): Boolean {
        val h = host?.lowercase() ?: return false
        return h == "dekudeals.com" || h.endsWith(".dekudeals.com")
    }
}

/** Colors from Deku Deals' own site. */
object Theme {
    /** The site's cyan. */
    val blue = Color(0xFF1CA8D9)
    /** The site's page background, so nothing shows where a page ends or isn't drawn yet. */
    fun page(dark: Boolean) = if (dark) Color(0xFF121416) else Color.White
}

/** The tabs of the official Deku Deals app's bottom bar, each a page on the site. */
enum class SiteTab(val title: String, val path: String, val icon: ImageVector) {
    HOME("Home", "/", Icons.Filled.Home),
    WISHLIST("Wishlist", "/wishlist", Icons.Filled.Favorite),
    SEARCH("Search", "/mobile/search", Icons.Filled.Search),
    COLLECTION("Collection", "/collection", Icons.Filled.Bookmark),
    BROWSE("Browse", "/", Icons.Filled.GridView);

    val rootUrl: String get() = Config.url(path)
}
