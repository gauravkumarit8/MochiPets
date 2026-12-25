package com.mochipets.app

/** Where the user wants the pet: walking on the screen, on the status bar, both, or neither. */
object PetPlacement {
    const val SCREEN = 0
    const val STATUS_BAR = 1
    const val BOTH = 2
    const val NONE = 3

    fun mode(roam: Boolean, statusBar: Boolean): Int = when {
        roam && statusBar -> BOTH
        roam -> SCREEN
        statusBar -> STATUS_BAR
        else -> NONE
    }

    fun roams(mode: Int): Boolean = mode == SCREEN || mode == BOTH

    fun onStatusBar(mode: Int): Boolean = mode == STATUS_BAR || mode == BOTH
}
