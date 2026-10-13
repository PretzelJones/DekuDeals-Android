package com.pattywagon.dekudeals

import android.content.Context
import android.webkit.WebView
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature

/**
 * The page scripts shared with the iOS app (the .js files in assets, copied from AdSlots.swift, OfferCheck.swift,
 * ImagePreload.swift and FormatRows.swift). iOS runs them when the document finishes parsing; Android can only add scripts at
 * document start, so each waits for DOMContentLoaded.
 */
object PageScripts {
    private val files = listOf("ad_slots.js", "offer_check.js", "image_preload.js", "format_rows.js", "scroll_restore.js")

    /** Adds the scripts to run on every page. False if this WebView can't; then call [source] after each load. */
    fun install(context: Context, web: WebView): Boolean {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) return false
        // Runs at document start itself (not at DOMContentLoaded), so the page is laid out wide from the start.
        val viewport = context.assets.open("viewport.js").bufferedReader().use { it.readText() }
        WebViewCompat.addDocumentStartJavaScript(web, viewport, setOf(Config.ORIGIN))
        WebViewCompat.addDocumentStartJavaScript(web, source(context), setOf(Config.ORIGIN))
        return true
    }

    private var cached: String? = null

    fun source(context: Context): String = cached ?: files.joinToString("\n") { name ->
        val js = context.assets.open(name).bufferedReader().use { it.readText() }
            .replace("__STORE_NAMES__", Stores.siteNamesJson)
        "(function () { var run = function () {\n$js\n};" +
            " if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', run); else run(); })();"
    }.also { cached = it }
}
