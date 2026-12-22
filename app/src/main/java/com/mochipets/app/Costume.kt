package com.mochipets.app

import android.content.SharedPreferences

/**
 * Outfits for the pets. All three are original designs.
 * [needsPlus] outfits are part of Mochi Plus.
 */
enum class Costume(val label: String, val needsPlus: Boolean) {
    NONE("No costume", false),
    CAPTAIN("Captain: cape and mask", false),
    VIKING("Thunder Viking: horned helmet and hammer", true),
    NINJA("Ninja: headband", true);

    companion object {
        fun fromName(name: String?): Costume = values().firstOrNull { it.name == name } ?: NONE

        /** The costume the user picked, or NONE if it needs Mochi Plus and the user does not have it. */
        fun selected(p: SharedPreferences): Costume {
            val c = fromName(p.getString(Prefs.KEY_COSTUME, null))
            return if (c.needsPlus && !Entitlements.hasPlus(p)) NONE else c
        }
    }
}
