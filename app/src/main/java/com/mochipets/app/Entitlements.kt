package com.mochipets.app

import android.content.SharedPreferences

/**
 * What the user has bought. Stored locally as a comma separated list of product ids and
 * refreshed from Google Play every time the app starts (see BillingManager), so refunds and
 * cancelled subscriptions are noticed. There is no server, so this is not tamper proof.
 */
object Entitlements {
    private const val KEY = "owned_products"

    /** Debug-build testing switch (see [devUnlock]). */
    const val KEY_DEV_UNLOCK = "dev_unlock"

    /** Live pets on app icons for users without Mochi Plus. */
    const val FREE_PERCHES = 2

    fun owned(p: SharedPreferences): Set<String> =
        (p.getString(KEY, "") ?: "").split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()

    fun setOwned(p: SharedPreferences, ids: Set<String>) {
        p.edit().putString(KEY, ids.sorted().joinToString(",")).apply()
    }

    fun has(p: SharedPreferences, id: String): Boolean = id in owned(p)

    /**
     * Testing aid: in DEBUG builds only (the APKs from GitHub Actions), the tester can switch on
     * Mochi Plus and every pet without buying. It does nothing in a release build, whatever is saved.
     */
    fun devUnlock(p: SharedPreferences, debug: Boolean = BuildConfig.DEBUG): Boolean =
        debug && p.getBoolean(KEY_DEV_UNLOCK, false)

    fun hasPlus(p: SharedPreferences): Boolean = has(p, Products.PLUS) || devUnlock(p)

    /** True when the user bought "Remove ads" or has Mochi Plus. */
    fun adsRemoved(p: SharedPreferences): Boolean = has(p, Products.REMOVE_ADS) || hasPlus(p)

    fun ownsPet(p: SharedPreferences, type: CharacterType): Boolean {
        val id = Products.petProduct(type) ?: return false
        return has(p, id) || devUnlock(p)
    }

    fun xpMultiplier(p: SharedPreferences): Int = if (hasPlus(p)) 2 else 1

    fun perchLimit(p: SharedPreferences): Int =
        if (hasPlus(p)) PerchStore.MAX_PERCHES else FREE_PERCHES
}
