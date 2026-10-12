package com.pattywagon.dekudeals

/** What a store sells, as far as the site shows it. */
enum class StoreKind {
    PHYSICAL, DIGITAL, BOTH;

    fun fits(format: Format): Boolean =
        format == Format.ALL || this == BOTH ||
            (this == PHYSICAL && format == Format.PHYSICAL) || (this == DIGITAL && format == Format.DIGITAL)
}

/** [siteName] is the name on the site's price rows (logo alt text) when it differs from [name]. */
data class Store(val key: String, val name: String, val kind: StoreKind, val siteName: String = name)

/** US stores from the site's Store filter (filter[store]=<key>). Same list and order as the iOS app. */
object Stores {
    /** In menu order. Nintendo Store and PlayStation Direct are left out on purpose (user choice). */
    val all = listOf(
        Store("amazon", "Amazon", StoreKind.BOTH, "Amazon.com"),
        Store("walmart", "Walmart", StoreKind.BOTH),
        Store("target", "Target", StoreKind.BOTH),
        Store("bestbuy", "Best Buy", StoreKind.BOTH),
        Store("gamestop", "GameStop", StoreKind.BOTH),
        Store("limitedrun", "Limited Run Games", StoreKind.PHYSICAL),
        Store("eshop", "Nintendo eShop", StoreKind.DIGITAL),
        Store("playstation_us", "PlayStation Store", StoreKind.DIGITAL),
        Store("microsoft_us", "Microsoft Store", StoreKind.DIGITAL),
    )

    fun store(key: String?): Store? = all.firstOrNull { it.key == key }

    fun selling(format: Format): List<Store> = all.filter { it.kind.fits(format) }

    /** Store key to site name, as JSON, for offer_check.js. */
    val siteNamesJson: String
        get() = all.joinToString(",", "{", "}") { "\"${it.key}\":\"${it.siteName}\"" }
}
