package com.mochipets.app

/**
 * The characters the user can pick. Behaviour differences live here (speed, climbing),
 * the drawing lives in a PetRenderer per character.
 *
 * Unlocking: Mochi is free. Other pets unlock by watching [adsToUnlock] rewarded ads,
 * or by raising Mochi to level [unlockLevel].
 */
enum class CharacterType(
    val id: String,
    val displayName: String,
    val tagline: String,
    val canClimb: Boolean,
    val speedMul: Float,
    val adsToUnlock: Int,
    val unlockLevel: Int
) {
    MOCHI("mochi", "Mochi", "Sleepy white cat. Climbs walls and naps a lot.", true, 1.0f, 0, 0),
    BHOLU("bholu", "Bholu", "Loyal, goofy street dog. Fast on the ground, barks when tapped.", false, 1.15f, 2, 3),
    JELLY("jelly", "Jelly", "Bouncy slime. Hops around and sticks to walls.", true, 0.85f, 2, 5),
    GHOST("ghost", "Boo", "Shy little ghost. Floats around and drifts up walls.", true, 0.9f, 3, 8),

    // Pets made from the user's own pictures (see CustomPets). Slot 1 is free, slots 2 and 3 are Mochi Plus.
    CUSTOM_1("custom1", "My pet 1", "Your own pet, made from your picture.", true, 1.0f, 0, 0),
    CUSTOM_2("custom2", "My pet 2", "Your own pet, made from your picture.", true, 1.0f, 0, 0),
    CUSTOM_3("custom3", "My pet 3", "Your own pet, made from your picture.", true, 1.0f, 0, 0);

    val isCustom: Boolean get() = id.startsWith("custom")

    /** Slot number 1 to 3 for a custom pet, 0 for the built-in pets. */
    val customSlot: Int get() = if (isCustom) id.removePrefix("custom").toIntOrNull() ?: 0 else 0

    /** The built-in pet whose drawing stands in where a custom picture cannot be used (status bar buddy and icons). */
    val artType: CharacterType get() = if (isCustom) MOCHI else this

    companion object {
        fun fromId(id: String?): CharacterType =
            values().firstOrNull { it.id == id } ?: MOCHI
    }
}
