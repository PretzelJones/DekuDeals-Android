package com.pattywagon.dekudeals

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.text.Normalizer
import java.util.Locale
import kotlin.concurrent.thread

/**
 * The subscription labels, switched in the account sheet (both default on; port of Subscriptions.swift). Deku Deals
 * puts "PlayStation Plus" on games itself; "Game Pass" is added by the app.
 */
class Subscriptions(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    var gamePass: Boolean
        get() = prefs.getBoolean("gamepass.enabled", true)
        set(value) = prefs.edit().putBoolean("gamepass.enabled", value).apply()
    var psPlus: Boolean
        get() = prefs.getBoolean("psplus.enabled", true)
        set(value) = prefs.edit().putBoolean("psplus.enabled", value).apply()

    /** Tells a page about the switches. */
    val script: String get() = "window.dekuSubscriptions && window.dekuSubscriptions($gamePass, $psPlus)"
}

/**
 * The games in Game Pass, from Microsoft's own public catalog (the one xbox.com reads; no sign-in; port of
 * GamePassCatalog.swift). Not a documented service, so every failure just means no labels.
 */
data class GamePassCatalog(
    val time: Long,
    /** Product ids in each plan. Every plan has all of the cheaper one's games, so [ultimate] is every game there is. */
    val essential: List<String>,
    val premium: List<String>,
    val ultimate: List<String>,
    /** Those of them that are for consoles. */
    val console: List<String>,
    /** Titles by product id. */
    val names: Map<String, String>,
) {
    /**
     * The label of every game by its key: the cheapest plan that has it, or "PC Game Pass" for games above Premium that
     * are only on PC. A game can be several products (console, PC); the cheapest plan of any of them counts.
     */
    fun labels(): Map<String, String> {
        val labels = mutableMapOf<String, String>()
        // From the dearest plan down, so the cheapest has the last word.
        for ((ids, label) in listOf(ultimate to "PC Game Pass", console to "Game Pass Ultimate", premium to "Game Pass Premium",
            essential to "Game Pass Essential")) {
            for (id in ids) names[id]?.let { labels[key(it)] = label }
        }
        labels.remove("")
        return labels
    }

    fun json(): String = JSONObject().put("time", time).put("essential", JSONArray(essential)).put("premium", JSONArray(premium))
        .put("ultimate", JSONArray(ultimate)).put("console", JSONArray(console)).put("names", JSONObject(names as Map<*, *>)).toString()

    companion object {
        /**
         * A title as the catalog and Deku Deals can both be compared by: letters and digits only, without the words the
         * store adds for the version it sells ("Xbox Series X|S", "Standard Edition", "(Game Preview)"). Other editions
         * and years ("Deluxe Edition", "(2008)") are different games and stay.
         */
        fun key(title: String): String {
            val plain = Normalizer.normalize(title.lowercase(Locale.US), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")
                .replace("&", " and ").replace(Regex("['’‘]"), "")
            var words = plain.split(Regex("[^\\p{L}\\p{M}\\p{N}]+")).filter { it.isNotEmpty() }
            if (words.firstOrNull() == "the") words = words.drop(1)
            while (true) {
                val ending = endings.firstOrNull { words.size > it.size && words.takeLast(it.size) == it } ?: break
                words = words.dropLast(ending.size)
            }
            return words.joinToString("")
        }

        private val endings = listOf(
            "for xbox series x s", "xbox series x s", "xbox series x", "for xbox one", "xbox one edition", "xbox one", "for xbox",
            "console edition", "windows edition", "digital standard edition", "standard edition", "digital version",
            "cross gen bundle", "cross gen edition", "game preview", "xbox one version", "pc", "for pc", "windows", "for windows",
            "windows 10", "for windows 10",
            // Hollow Knight's name on consoles.
            "voidheart edition",
        ).map { it.split(" ") }

        fun parse(text: String): GamePassCatalog? = try {
            val o = JSONObject(text)
            val names = o.getJSONObject("names")
            GamePassCatalog(o.getLong("time"), strings(o.getJSONArray("essential")), strings(o.getJSONArray("premium")),
                strings(o.getJSONArray("ultimate")), strings(o.getJSONArray("console")), names.keys().asSequence().associateWith { names.getString(it) })
        } catch (e: Exception) {
            null
        }

        private fun strings(array: JSONArray) = (0 until array.length()).map { array.getString(it) }

        /** The product ids in one of the catalog's lists (its first entry describes the list). */
        fun ids(text: String): List<String> = JSONArray(text).objects().mapNotNull { it.optStringOrNull("id") }

        /** Titles by product id from the store's answer. */
        fun names(text: String): Map<String, String> = JSONObject(text).getJSONArray("Products").objects().mapNotNull { product ->
            val title = product.optJSONArray("LocalizedProperties")?.optJSONObject(0)?.optStringOrNull("ProductTitle")
            title?.let { product.getString("ProductId") to it }
        }.toMap()
    }
}

/** Game Pass labels by title, looked up at most once a day: a small list for each plan, and titles only for games not seen before. */
class GamePass(context: Context, private val subscriptions: Subscriptions) {
    private val file = File(context.cacheDir, "gamepass.json")
    private var catalog: GamePassCatalog? = null
    @Volatile private var labels: Map<String, String> = emptyMap()
    private var loading = false
    private var retryAfter = 0L

    /** The labels of those of [titles] that are in Game Pass. Runs on a background thread. */
    fun labels(titles: List<String>): Map<String, String> {
        if (!subscriptions.gamePass) return emptyMap()
        load()
        val labels = labels
        return titles.mapNotNull { title -> labels[GamePassCatalog.key(title)]?.let { title to it } }.toMap()
    }

    @Synchronized
    private fun load() {
        if (catalog == null && file.exists()) {
            (try { GamePassCatalog.parse(file.readText()) } catch (e: Exception) { null })?.let(::use)
        }
        val now = System.currentTimeMillis()
        val known = catalog
        if (known != null && now - known.time < 24 * 3600 * 1000L) return
        if (now < retryAfter || loading) return
        // Yesterday's list will do while today's loads.
        if (known == null) refresh(emptyMap()) else {
            loading = true
            thread { refresh(known.names) }
        }
    }

    private fun refresh(known: Map<String, String>) {
        val fresh = try { fetch(known) } catch (e: Exception) { null }
        synchronized(this) {
            if (fresh != null) use(fresh) else retryAfter = System.currentTimeMillis() + 10 * 60 * 1000
            loading = false
        }
        if (fresh != null) try { file.writeText(fresh.json()) } catch (e: Exception) {}
    }

    private fun use(new: GamePassCatalog) {
        catalog = new
        labels = new.labels()
    }

    private fun fetch(known: Map<String, String>): GamePassCatalog {
        val ultimate = list("97c6c862-d28a-4907-a3d5-c401f2296a53")
        val console = list("f6f1f99f-9b49-4ccd-b3bf-4d9767a77f5e")
        val premium = list("09a72c0d-c466-426a-9580-b78955d8173a")
        val essential = list("34031711-5a70-4196-bab7-45757dc2294e")
        val all = (ultimate + console).toSet()
        val names = known.filterKeys { it in all }.toMutableMap()
        for (some in all.filter { it !in names }.sorted().chunked(200)) {
            names += GamePassCatalog.names(get("https://displaycatalog.mp.microsoft.com/v7.0/products?bigIds=${some.joinToString(",")}&market=US&languages=en-us&fieldsTemplate=browse"))
        }
        return GamePassCatalog(System.currentTimeMillis(), essential, premium, ultimate, console, names)
    }

    /** One plan's product ids. An empty list is a failure: without it, its games would be labelled with a dearer plan. */
    private fun list(id: String): List<String> =
        GamePassCatalog.ids(get("https://catalog.gamepass.com/sigls/v2?id=$id&language=en-us&market=US")).ifEmpty { throw IllegalStateException("empty list") }

    private fun get(address: String): String {
        val connection = URL(address).openConnection() as HttpURLConnection
        connection.connectTimeout = 20000
        connection.readTimeout = 20000
        try {
            if (connection.responseCode != 200) throw IllegalStateException("Game Pass ${connection.responseCode}")
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }
}
