package com.mochipets.app

/**
 * Product ids. They must match the ids created in Play Console exactly.
 *
 * One-time products (type "One-time product"): REMOVE_ADS, PET_BHOLU, PET_JELLY, PET_BOO.
 * Subscription: PLUS, with two base plans whose ids are PLUS_MONTHLY and PLUS_YEARLY.
 */
object Products {
    const val REMOVE_ADS = "remove_ads"
    const val PET_BHOLU = "pet_bholu"
    const val PET_JELLY = "pet_jelly"
    const val PET_BOO = "pet_boo"
    const val PLUS = "mochi_plus"
    const val PLUS_MONTHLY = "monthly"
    const val PLUS_YEARLY = "yearly"

    val oneTime: List<String> = listOf(REMOVE_ADS, PET_BHOLU, PET_JELLY, PET_BOO)

    /** The product that unlocks a pet, or null for the free pet. */
    fun petProduct(type: CharacterType): String? = when (type) {
        CharacterType.BHOLU -> PET_BHOLU
        CharacterType.JELLY -> PET_JELLY
        CharacterType.GHOST -> PET_BOO
        else -> null
    }
}
