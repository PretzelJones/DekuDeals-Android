package com.pattywagon.dekudeals

import android.webkit.WebResourceResponse

/**
 * Blocks requests to ad networks, at the user's request. Same domain list as AdBlock.swift in the iOS app.
 * Cloudflare's bot check and the site's own analytics are not on it.
 */
object AdBlock {
    private val domains = listOf(
        "intergient.com", "playwire.com",
        "doubleclick.net", "googlesyndication.com", "googletagservices.com", "googleadservices.com",
        "adservice.google.com", "imasdk.googleapis.com",
        "amazon-adsystem.com", "adnxs.com", "rubiconproject.com", "pubmatic.com", "openx.net",
        "casalemedia.com", "indexww.com", "criteo.com", "criteo.net", "3lift.com", "triplelift.com",
        "sharethrough.com", "adsrvr.org", "smartadserver.com", "yieldmo.com", "media.net", "teads.tv",
        "taboola.com", "outbrain.com", "gumgum.com", "kargo.com", "sonobi.com", "33across.com",
        "lijit.com", "sovrn.com", "moatads.com", "adsafeprotected.com", "doubleverify.com",
        "confiant-integrations.net", "id5-sync.com", "rlcdn.com",
    )

    /** The domain or one of its subdomains. */
    fun blocks(host: String?): Boolean {
        val h = host?.lowercase() ?: return false
        return domains.any { h == it || h.endsWith(".$it") }
    }

    /** An empty answer for a blocked request. */
    fun empty() = WebResourceResponse("text/plain", "utf-8", 204, "No Content", emptyMap(), null)
}
