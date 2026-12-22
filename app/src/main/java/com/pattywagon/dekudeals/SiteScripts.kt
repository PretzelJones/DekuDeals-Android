package com.pattywagon.dekudeals

import android.content.Context
import android.webkit.WebView
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature

/**
 * The page scripts of the iOS app (assets/scripts, copied by tools/sync_scripts.py; don't edit them here). On iOS
 * they talk to the app through `window.webkit.messageHandlers.<name>.postMessage`; here a small bridge gives the page
 * that same object, passing each message to [SitePage] through the `DekuBridge` interface. Scripts iOS runs when the
 * document has been parsed wait for DOMContentLoaded; all of them run in the main frame only.
 */
object SiteScripts {
    private const val BRIDGE = """
        (function () {
          if (window.top !== window || !window.DekuBridge) return;
          var handler = function (name) {
            return { postMessage: function (body) { DekuBridge.post(name, typeof body === 'string' ? body : JSON.stringify(body)); } };
          };
          window.webkit = { messageHandlers: {
            ready: handler('ready'), menu: handler('menu'), listControls: handler('listControls'),
            listPanel: handler('listPanel'), gamefly: handler('gamefly'), gamepass: handler('gamepass')
          } };
        })();
    """

    /**
     * Android's own additions: the page ends above the floating bars (iOS keeps that room with the scroll view's
     * inset; here the app sets `--deku-bottom`).
     */
    private const val ANDROID = """
        (function () {
          if (window.top !== window || !window.DekuBridge) return;
          var style = document.createElement('style');
          style.textContent = 'html{padding-bottom:var(--deku-bottom,0px) !important}';
          (document.head || document.documentElement).appendChild(style);
          // Locked at the page's width, like an app: no zoom.
          var lock = function () {
            var m = document.querySelector('meta[name=viewport]');
            if (!m) { m = document.createElement('meta'); m.name = 'viewport'; (document.head || document.documentElement).appendChild(m); }
            m.content = 'width=device-width, initial-scale=1, maximum-scale=1, user-scalable=no';
          };
          lock();
          document.addEventListener('DOMContentLoaded', lock);
          // The room for the bars, at once (the app sets it again once the page is in).
          try {
            var room = JSON.parse(DekuBridge.insets());
            document.documentElement.style.setProperty('--deku-top', room.top + 'px');
            document.documentElement.style.setProperty('--deku-bottom', room.bottom + 'px');
          } catch (e) {}
        })();
    """

    private var cached: String? = null

    /** Everything, as one script to run at document start, with the subscription switches as they are now. */
    fun source(context: Context, subscriptions: Subscriptions): String = scripts(context)
        .replace("gamePass: GAMEPASS,", "gamePass: ${subscriptions.gamePass},").replace("psPlus: PSPLUS }", "psPlus: ${subscriptions.psPlus} }")

    private fun scripts(context: Context): String = cached ?: buildString {
        append(BRIDGE).append('\n').append(ANDROID).append('\n')
        val index = context.assets.open("scripts/index.txt").bufferedReader().use { it.readLines() }
        for (line in index) {
            val (name, time) = line.trim().split(" ").takeIf { it.size == 2 } ?: continue
            val js = context.assets.open("scripts/$name.js").bufferedReader().use { it.readText() }
            append("(function () { if (window.top !== window) return; var run = function () {\n")
            append(js)
            append("\n};")
            if (time == "end") {
                append(" if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', run); else run();")
            } else {
                append(" run();")
            }
            append(" })();\n")
        }
    }.also { cached = it }

    /** Adds the scripts to run on every page of the site. False if this WebView can't; then call [source] after each load. */
    fun install(context: Context, web: WebView, subscriptions: Subscriptions): Boolean {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) return false
        WebViewCompat.addDocumentStartJavaScript(web, source(context, subscriptions), setOf("https://www.dekudeals.com", "https://dekudeals.com"))
        return true
    }
}
