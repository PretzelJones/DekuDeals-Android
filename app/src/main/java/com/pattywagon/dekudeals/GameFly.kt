package com.pattywagon.dekudeals

import android.content.Context
import android.content.Intent
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.Normalizer
import java.util.Locale

/** One way GameFly offers a game: renting it on the plan, or buying a new or used copy. */
data class GameFlyRow(val platform: String, val label: String, val price: String?, val url: String) {
    fun json(): JSONObject = JSONObject().put("platform", platform).put("label", label).put("price", price ?: JSONObject.NULL).put("url", url)
}

/**
 * GameFly's public store search (the same one gamefly.com uses; no sign-in), plus the rental offer (port of
 * GameFly.swift). The two sites share no game ids, so a game is matched by exact title and platform: no match shows
 * nothing.
 */
object GameFly {
    private const val SEARCH_URL = "https://api.gamefly.com/api/ProductQuery/Search"

    /** GameFly's platform ids, from the site's own queries. */
    fun platformId(name: String): Int? {
        val n = name.lowercase(Locale.US)
        return when {
            "switch 2" in n -> 1275
            "switch" in n -> 1245
            "ps5" in n -> 1260
            "ps4" in n -> 1225
            "xbox one" in n -> 1215
            "xbox" in n -> 1265
            else -> null
        }
    }

    fun platformName(id: Int) = when (id) {
        1275 -> "Switch 2"; 1245 -> "Switch"; 1260 -> "PS5"; 1225 -> "PS4"; 1215 -> "Xbox One"; 1265 -> "Xbox Series X"
        else -> "Other"
    }

    /** Lowercase letters and digits only, "&" as "and", no leading "the". */
    fun normalized(title: String): String {
        var text = title.lowercase(Locale.US).replace("&", " and ")
        text = Normalizer.normalize(text, Normalizer.Form.NFC).map { if (it.isLetterOrDigit()) it else ' ' }.joinToString("")
        val joined = mutableListOf<String>()
        for (word in text.split(" ").filter { it.isNotEmpty() }) {
            if (word == "s" && joined.isNotEmpty()) joined[joined.size - 1] = joined.last() + "s" else joined.add(word)
        }
        if (joined.firstOrNull() == "the") joined.removeAt(0)
        return joined.joinToString(" ")
    }

    /** GameFly's offers for [title] on any of [platforms]: rentals first, then copies for sale, cheapest first. */
    fun rows(title: String, platforms: List<String>, budgetOnly: Boolean): List<GameFlyRow> {
        val ids = platforms.mapNotNull(::platformId).toSet()
        if (ids.isEmpty()) return emptyList()
        val all = search(title, "ProductType eq 'Games'")
        val budget = if (budgetOnly) {
            products(search(title, "ProductType eq 'Games' and Explore/any(e:e eq 'Budget Playable')")).map { it.optInt("id") }.toSet()
        } else null
        return parse(all, title, ids, budget)
    }

    private fun search(title: String, filter: String): String {
        val body = JSONObject()
            .put("searchTerm", title).put("pageIndex", 1).put("pageSize", 20).put("allWords", true).put("fuzzy", true)
            .put("filterExpression", filter).put("facetsToSelect", JSONArray()).put("sortExpression", "")
        val connection = URL(SEARCH_URL).openConnection() as HttpURLConnection
        connection.requestMethod = "POST"
        connection.connectTimeout = 15000
        connection.readTimeout = 15000
        connection.doOutput = true
        connection.setRequestProperty("X-SOURCE", "GFRES")
        connection.setRequestProperty("Content-Type", "application/json")
        try {
            connection.outputStream.use { it.write(body.toString().toByteArray()) }
            if (connection.responseCode != 200) throw IllegalStateException("GameFly ${connection.responseCode}")
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private fun products(text: String): List<JSONObject> =
        JSONObject(text).optJSONObject("itemPage")?.optJSONArray("items").objects()

    /** [only]: the products to show (null: all of them). */
    fun parse(text: String, title: String, platformIds: Set<Int>, only: Set<Int>? = null): List<GameFlyRow> {
        val wanted = normalized(title)
        val rentals = mutableListOf<GameFlyRow>()
        val sales = mutableListOf<Pair<Double, GameFlyRow>>()
        for (product in products(text)) {
            val id = product.optInt("id")
            val platformId = if (product.isNull("platformId")) continue else product.optInt("platformId")
            if (platformId !in platformIds || normalized(product.optString("title")) != wanted) continue
            if (only != null && id !in only) continue
            val platform = platformName(platformId)
            val slug = product.optStringOrNull("uriSafeTitle") ?: "game"
            val url = "https://www.gamefly.com/game/$slug/$id"
            for (offer in product.optJSONArray("offerActions").objects()) {
                when (offer.optStringOrNull("offerActionType")) {
                    "Rent" -> if (rentals.none { it.platform == platform }) rentals.add(GameFlyRow(platform, "Rent", null, url))
                    "Purchase" -> {
                        val price = amount(offer.optJSONObject("purchasePrice")) ?: amount(offer.optJSONObject("listPrice")) ?: continue
                        val base = when {
                            offer.optBoolean("isPreorderOffer") -> "Pre-order"
                            offer.optBoolean("skuIsUsed") -> "Used"
                            else -> "New"
                        }
                        val label = if (offer.optBoolean("excludesPackaging")) "$base, disc only" else base
                        sales.add(price to GameFlyRow(platform, label, String.format(Locale.US, "$%.2f", price), url))
                    }
                }
            }
        }
        return rentals + sales.sortedBy { it.first }.map { it.second }
    }

    private fun amount(money: JSONObject?): Double? =
        if (money == null || money.isNull("amount")) null else money.optDouble("amount")

    /** GameFly links open in whichever app handles gamefly.com links, else the browser. */
    fun isGameFly(uri: Uri): Boolean {
        val host = uri.host?.lowercase() ?: return false
        return uri.scheme == "https" && (host == "gamefly.com" || host.endsWith(".gamefly.com"))
    }

    fun open(context: Context, uri: Uri) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
        }
    }
}

/** The GameFly settings in the account sheet: GameFly on game pages at all (default on), and only Budget Playable games (default on). */
class GameFlyPlan(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    var enabled: Boolean
        get() = prefs.getBoolean("gamefly.enabled", true)
        set(value) = prefs.edit().putBoolean("gamefly.enabled", value).apply()
    var budget: Boolean
        get() = prefs.getBoolean("gamefly.budgetPlan", true)
        set(value) = prefs.edit().putBoolean("gamefly.budgetPlan", value).apply()
}

/** Results kept for half an hour so reopening a game doesn't search again. */
class GameFlyCache(private val plan: GameFlyPlan) {
    private val saved = mutableMapOf<String, Pair<Long, List<GameFlyRow>>>()

    /** Runs on a background thread. */
    @Synchronized
    fun rows(title: String, platforms: List<String>): List<GameFlyRow> {
        if (!plan.enabled) return emptyList()
        val budget = plan.budget
        val key = GameFly.normalized(title) + "|" + platforms.sorted().joinToString(",") + if (budget) "|budget" else ""
        saved[key]?.let { (time, rows) -> if (System.currentTimeMillis() - time < 30 * 60 * 1000) return rows }
        val fresh = try { GameFly.rows(title, platforms, budget) } catch (e: Exception) { return emptyList() }
        saved[key] = System.currentTimeMillis() to fresh
        return fresh
    }
}
