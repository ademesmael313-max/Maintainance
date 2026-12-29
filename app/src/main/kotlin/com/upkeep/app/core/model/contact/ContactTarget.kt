package com.upkeep.app.core.model.contact

/**
 * What a free-text technician contact actually is.
 *
 * The field is deliberately free text — "Ahmed, 0911 234 567", "support@example.com",
 * "the man at the end of the street" are all legitimate answers. This decides, without
 * guessing anything the user did not write, which of the three things the app can do with it:
 * dial it, mail it, or copy it so it can be pasted somewhere else.
 *
 * Pure Kotlin, so the awkward cases are tests: a number with spaces, a number with a leading
 * plus, an email with digits in it, a note that only looks like a number.
 */
sealed interface ContactTarget {

    /** Something that can be dialled: digits and a possible leading plus. */
    data class Phone(val number: String) : ContactTarget

    /** Something that can be mailed. */
    data class Email(val address: String) : ContactTarget

    /** Not a number or an address; the best the app can do is hand it back. */
    data class Clipboard(val text: String) : ContactTarget

    companion object {
        /** Below this, a run of digits is a house number or a year, not a phone number. */
        private const val MIN_PHONE_DIGITS = 7

        fun of(contact: String?): ContactTarget? {
            val text = contact?.trim().orEmpty()
            if (text.isEmpty()) return null

            val digits = text.count { it.isDigit() }
            val looksLikeEmail = text.contains('@') && text.substringAfter('@').contains('.')

            return when {
                // An address that also has digits ("support2@example.com") is still an address.
                looksLikeEmail -> Email(text)
                digits >= MIN_PHONE_DIGITS -> Phone(dialable(text))
                else -> Clipboard(text)
            }
        }

        /** Keeps an international prefix, drops spaces, dashes and anything else a dialer refuses. */
        private fun dialable(text: String): String = buildString {
            text.forEachIndexed { index, character ->
                if (character.isDigit()) append(character)
                else if (character == '+' && index == 0) append(character)
            }
        }
    }
}
