package com.mochipets.app

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams

/**
 * Google Play Billing (library 9.x), one shared connection for the whole app.
 *
 * What it does: connects to Play, loads product prices, starts purchases, acknowledges them,
 * and rebuilds the local [Entitlements] from the purchases Play reports (so Restore, refunds
 * and cancelled subscriptions all work). Call [connect] from every screen's onResume.
 */
object BillingManager {

    private const val OK = BillingClient.BillingResponseCode.OK

    private val main = Handler(Looper.getMainLooper())
    private var client: BillingClient? = null
    private var connecting = false
    private lateinit var appContext: Context
    private val details = HashMap<String, ProductDetails>()

    /** Called on the main thread when prices or ownership changed. */
    var onChanged: (() -> Unit)? = null

    /** Called on the main thread with a short message for the user. */
    var onMessage: ((String) -> Unit)? = null

    val isReady: Boolean get() = client?.isReady == true

    private val purchasesListener = PurchasesUpdatedListener { result, purchases ->
        main.post {
            when (result.responseCode) {
                OK -> {
                    if (purchases != null && purchases.any { it.purchaseState == Purchase.PurchaseState.PENDING }) {
                        message("Your payment is pending. The purchase unlocks when it is approved.")
                    }
                    refreshPurchases(announce = true)
                }
                BillingClient.BillingResponseCode.USER_CANCELED -> Unit
                BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> refreshPurchases(announce = false)
                else -> message("The purchase did not go through. Please try again later.")
            }
        }
    }

    fun connect(context: Context) {
        appContext = context.applicationContext
        val c = client ?: BillingClient.newBuilder(appContext)
            .setListener(purchasesListener)
            .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
            .enableAutoServiceReconnection()
            .build()
            .also { client = it }
        if (c.isReady) {
            refreshPurchases(announce = false)
            if (details.isEmpty()) loadDetails()
            return
        }
        if (connecting) return
        connecting = true
        c.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(billingResult: BillingResult) {
                main.post {
                    connecting = false
                    if (billingResult.responseCode == OK) {
                        loadDetails()
                        refreshPurchases(announce = false)
                    }
                    onChanged?.invoke()
                }
            }

            override fun onBillingServiceDisconnected() {
                connecting = false
            }
        })
    }

    // ---------- prices ----------

    private fun loadDetails() {
        val c = client ?: return
        query(c, Products.oneTime, BillingClient.ProductType.INAPP)
        query(c, listOf(Products.PLUS), BillingClient.ProductType.SUBS)
    }

    private fun query(c: BillingClient, ids: List<String>, type: String) {
        val products = ids.map {
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(it)
                .setProductType(type)
                .build()
        }
        val params = QueryProductDetailsParams.newBuilder().setProductList(products).build()
        c.queryProductDetailsAsync(params) { result, queryResult ->
            if (result.responseCode == OK) {
                val list = queryResult.productDetailsList
                main.post {
                    for (d in list) details[d.productId] = d
                    onChanged?.invoke()
                }
            }
        }
    }

    /** Localized price of a one-time product, or null if Play has not returned it (yet). */
    fun price(productId: String): String? =
        details[productId]?.oneTimePurchaseOfferDetails?.formattedPrice

    /** Localized recurring price of a Mochi Plus base plan, or null if not loaded. */
    fun plusPrice(basePlanId: String): String? {
        val offer = plusOffer(basePlanId) ?: return null
        return offer.pricingPhases.pricingPhaseList.lastOrNull()?.formattedPrice
    }

    private fun plusOffer(basePlanId: String): ProductDetails.SubscriptionOfferDetails? {
        val all = details[Products.PLUS]?.subscriptionOfferDetails ?: return null
        val forPlan = all.filter { it.basePlanId == basePlanId }
        // Prefer the plain base plan (no promotional offer attached).
        return forPlan.firstOrNull { it.offerId == null } ?: forPlan.firstOrNull()
    }

    // ---------- buying ----------

    /** Starts the Google Play purchase screen. Returns an error message for the user, or null if it started. */
    fun buy(activity: Activity, productId: String, basePlanId: String? = null): String? {
        val c = client
        if (c == null || !c.isReady) return "Google Play is not available right now. Please try again in a moment."
        val d = details[productId]
            ?: return "Prices are still loading. Check your internet connection and try again."
        val prefs = activity.getSharedPreferences(Prefs.NAME, Context.MODE_PRIVATE)
        if (Entitlements.has(prefs, productId)) return "You already own this."

        val token: String? = if (productId == Products.PLUS) {
            plusOffer(basePlanId ?: Products.PLUS_MONTHLY)?.offerToken
                ?: return "This plan is not available right now."
        } else {
            d.oneTimePurchaseOfferDetailsList?.firstOrNull()?.offerToken
        }
        val pdp = BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(d)
        if (token != null) pdp.setOfferToken(token)
        val flow = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(pdp.build()))
            .build()
        val r = c.launchBillingFlow(activity, flow)
        return if (r.responseCode == OK) null else "Could not open Google Play (${r.debugMessage})."
    }

    // ---------- ownership ----------

    /** Asks Play what the user owns, acknowledges new purchases and rebuilds the local entitlements. */
    fun refreshPurchases(announce: Boolean) {
        val c = client ?: return
        if (!c.isReady) return
        val found = HashSet<String>()
        val inapp = QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build()
        val subs = QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.SUBS).build()
        c.queryPurchasesAsync(inapp) { r1, list1 ->
            val ok1 = r1.responseCode == OK
            if (ok1) collect(c, list1, found)
            c.queryPurchasesAsync(subs) { r2, list2 ->
                val ok2 = r2.responseCode == OK
                if (ok2) collect(c, list2, found)
                // Only replace the saved list when both answers are complete,
                // so a network hiccup never takes away something the user paid for.
                if (ok1 && ok2) main.post { applyOwned(found, announce) }
            }
        }
    }

    private fun collect(c: BillingClient, purchases: List<Purchase>, into: MutableSet<String>) {
        for (p in purchases) {
            if (p.purchaseState != Purchase.PurchaseState.PURCHASED) continue
            into.addAll(p.products)
            if (!p.isAcknowledged) {
                val ack = AcknowledgePurchaseParams.newBuilder().setPurchaseToken(p.purchaseToken).build()
                c.acknowledgePurchase(ack) { _ -> }
            }
        }
    }

    private fun applyOwned(found: Set<String>, announce: Boolean) {
        val prefs = appContext.getSharedPreferences(Prefs.NAME, Context.MODE_PRIVATE)
        val before = Entitlements.owned(prefs)
        if (before != found) {
            Entitlements.setOwned(prefs, found)
            if (announce && (found - before).isNotEmpty()) message("Purchase complete. Thank you!")
            onChanged?.invoke()
        }
    }

    private fun message(text: String) {
        onMessage?.invoke(text)
    }
}
