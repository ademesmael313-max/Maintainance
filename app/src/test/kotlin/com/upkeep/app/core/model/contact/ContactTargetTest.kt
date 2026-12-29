package com.upkeep.app.core.model.contact

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ContactTargetTest {

    @Test
    fun `an empty contact is nothing at all`() {
        assertNull(ContactTarget.of(null))
        assertNull(ContactTarget.of("   "))
    }

    @Test
    fun `a number is dialled, with the spaces removed`() {
        assertEquals(ContactTarget.Phone("0911234567"), ContactTarget.of("0911 234 567"))
    }

    @Test
    fun `an international prefix survives the cleaning`() {
        assertEquals(ContactTarget.Phone("+251911234567"), ContactTarget.of("+251 911 234 567"))
    }

    @Test
    fun `an address is mailed even when it contains digits`() {
        assertEquals(
            ContactTarget.Email("support2@example.com"),
            ContactTarget.of("support2@example.com"),
        )
    }

    @Test
    fun `a note is neither dialled nor mailed, it is copied`() {
        assertEquals(
            ContactTarget.Clipboard("the man at the end of the street"),
            ContactTarget.of("the man at the end of the street"),
        )
        // Four digits is a house number, not a phone number.
        assertEquals(ContactTarget.Clipboard("Block 4, house 12"), ContactTarget.of("Block 4, house 12"))
    }
}
