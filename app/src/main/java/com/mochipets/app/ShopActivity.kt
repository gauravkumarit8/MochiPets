package com.mochipets.app

import android.app.Activity
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.view.WindowInsets
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/**
 * The shop: Mochi Plus (subscription), Remove ads, and one-time pet purchases.
 * Prices always come from Google Play (localized); nothing is priced in code.
 */
class ShopActivity : Activity() {

    private lateinit var prefs: SharedPreferences
    private lateinit var content: LinearLayout
    private val ink = Color.parseColor("#3A2A33")
    private val soft = Color.parseColor("#7A6A73")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences(Prefs.NAME, MODE_PRIVATE)
        val pad = dp(20)
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad * 2, pad, pad)
            setBackgroundColor(Color.parseColor("#FFF7FA"))
        }
        val scroll = ScrollView(this).apply {
            clipToPadding = false
            addView(content)
        }
        scroll.setOnApplyWindowInsetsListener { _, insets ->
            val top: Int
            val bottom: Int
            if (Build.VERSION.SDK_INT >= 30) {
                val bars = insets.getInsets(WindowInsets.Type.systemBars())
                top = bars.top
                bottom = bars.bottom
            } else {
                top = insets.systemWindowInsetTop
                bottom = insets.systemWindowInsetBottom
            }
            content.setPadding(pad, top + dp(16), pad, bottom + pad)
            insets
        }
        setContentView(scroll)
        render()
    }

    override fun onResume() {
        super.onResume()
        BillingManager.onChanged = { render() }
        BillingManager.onMessage = { Toast.makeText(this, it, Toast.LENGTH_LONG).show() }
        BillingManager.connect(this)
        render()
    }

    override fun onPause() {
        BillingManager.onChanged = null
        BillingManager.onMessage = null
        super.onPause()
    }

    private fun render() {
        content.removeAllViews()
        content.addView(text("Shop", 28f, ink))
        content.addView(text("Mochi Pets is free. These are optional ways to support the app.", 14f, soft, top = 4))
        if (!BillingManager.isReady) {
            content.addView(text("Connecting to Google Play... If this stays, check your internet connection.", 13f, soft, top = 10))
        }

        // Mochi Plus
        val plus = Entitlements.hasPlus(prefs)
        card("Mochi Plus", "No ads, double XP, and up to ${PerchStore.MAX_PERCHES} live pets on app icons " +
            "(free: ${Entitlements.FREE_PERCHES}). Cancel any time in Google Play.") { box ->
            if (plus) {
                box.addView(text("You have Mochi Plus. Thank you!", 15f, ink, top = 8))
                box.addView(button("Manage subscription") {
                    val uri = Uri.parse("https://play.google.com/store/account/subscriptions?sku=${Products.PLUS}&package=$packageName")
                    startActivity(Intent(Intent.ACTION_VIEW, uri))
                })
            } else {
                box.addView(buyButton("Monthly", BillingManager.plusPrice(Products.PLUS_MONTHLY), "/ month") {
                    start(Products.PLUS, Products.PLUS_MONTHLY)
                })
                box.addView(buyButton("Yearly", BillingManager.plusPrice(Products.PLUS_YEARLY), "/ year") {
                    start(Products.PLUS, Products.PLUS_YEARLY)
                })
            }
        }

        // Remove ads
        card("Remove ads", "No ads at all. One payment. Pets are not included.") { box ->
            when {
                Entitlements.has(prefs, Products.REMOVE_ADS) -> box.addView(text("Purchased", 15f, ink, top = 8))
                plus -> box.addView(text("Included in Mochi Plus", 15f, ink, top = 8))
                else -> box.addView(buyButton("Remove ads", BillingManager.price(Products.REMOVE_ADS), "") {
                    start(Products.REMOVE_ADS, null)
                })
            }
        }

        // Pets
        for (type in CharacterType.values()) {
            val id = Products.petProduct(type) ?: continue
            card(type.displayName, type.tagline) { box ->
                if (Unlocks.isUnlocked(prefs, type)) {
                    box.addView(text("Unlocked", 15f, ink, top = 8))
                } else {
                    box.addView(buyButton("Unlock ${type.displayName}", BillingManager.price(id), "") {
                        start(id, null)
                    })
                }
            }
        }

        if (BuildConfig.DEBUG) {
            content.addView(CheckBox(this).apply {
                text = "Testing only: unlock Mochi Plus and every pet (this test build only)"
                setTextColor(ink)
                isChecked = prefs.getBoolean(Entitlements.KEY_DEV_UNLOCK, false)
                setOnCheckedChangeListener { _, checked ->
                    prefs.edit().putBoolean(Entitlements.KEY_DEV_UNLOCK, checked).apply()
                    render()
                }
            })
        }
        content.addView(Button(this).apply {
            text = "Restore purchases"
            setOnClickListener {
                if (!BillingManager.isReady) {
                    Toast.makeText(this@ShopActivity, "Google Play is not available right now.", Toast.LENGTH_SHORT).show()
                } else {
                    BillingManager.refreshPurchases(announce = true)
                    Toast.makeText(this@ShopActivity, "Checking your purchases...", Toast.LENGTH_SHORT).show()
                }
            }
        })
        content.addView(text(
            "Purchases are handled by Google Play and tied to your Google account. " +
                "If you reinstall or change phones, use Restore purchases.", 12f, soft, top = 12
        ))
    }

    private fun start(productId: String, basePlan: String?) {
        val error = BillingManager.buy(this, productId, basePlan)
        if (error != null) Toast.makeText(this, error, Toast.LENGTH_LONG).show()
    }

    private fun card(title: String, body: String, fill: (LinearLayout) -> Unit) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(Color.WHITE)
                setStroke(dp(1), Color.parseColor("#F3D5DF"))
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        }
        box.addView(text(title, 18f, ink))
        box.addView(text(body, 14f, soft, top = 4))
        fill(box)
        content.addView(box)
    }

    private fun buyButton(label: String, price: String?, suffix: String, onClick: () -> Unit): Button =
        Button(this).apply {
            text = if (price == null) "$label (loading price...)" else "$label  -  $price $suffix".trim()
            isEnabled = price != null
            setOnClickListener { onClick() }
        }

    private fun button(label: String, onClick: () -> Unit): Button =
        Button(this).apply {
            text = label
            setOnClickListener { onClick() }
        }

    private fun text(s: String, size: Float, color: Int, top: Int = 0): TextView =
        TextView(this).apply {
            text = s
            textSize = size
            setTextColor(color)
            gravity = Gravity.START
            setPadding(0, dp(top), 0, 0)
        }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
}
