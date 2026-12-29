package com.upkeep.app.core.model

/**
 * What the free version allows.
 *
 * One rule, and it is about *adding*: a free library holds [ITEM_LIMIT] things and the next one
 * needs the unlock. Nothing here can take away a row that already exists — editing, completing,
 * deleting, exporting and restoring are never gated, because a limit that hides the user's own
 * data is a data-loss bug wearing a price tag.
 */
object FreeTier {

    const val ITEM_LIMIT = 12

    /** True when another thing may be created. */
    fun allowsNewItem(isPro: Boolean, itemCount: Int): Boolean = isPro || itemCount < ITEM_LIMIT

    /** How many more can be added, or null when the limit does not apply. */
    fun remaining(isPro: Boolean, itemCount: Int): Int? =
        if (isPro) null else (ITEM_LIMIT - itemCount).coerceAtLeast(0)
}
