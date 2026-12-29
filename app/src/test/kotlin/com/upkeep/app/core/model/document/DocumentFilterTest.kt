package com.upkeep.app.core.model.document

import com.upkeep.app.core.model.DocumentType
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentFilterTest {

    private fun facets(
        type: DocumentType = DocumentType.RECEIPT,
        itemId: Long = 1L,
        documentDate: LocalDate? = LocalDate.of(2025, 6, 1),
        addedAt: LocalDate = LocalDate.of(2026, 1, 15),
    ) = DocumentFilters.facetsOf(type, itemId, documentDate, addedAt)

    @Test
    fun `an empty filter matches everything`() {
        assertTrue(DocumentFilters.matches(facets(), DocumentFilter()))
        assertFalse(DocumentFilter().isActive)
    }

    @Test
    fun `the year comes from the document, not from when it was scanned`() {
        assertEquals(2025, DocumentFilters.yearOf(LocalDate.of(2025, 6, 1), LocalDate.of(2026, 1, 15)))
    }

    @Test
    fun `a document with no date belongs to the year it was added`() {
        assertEquals(2026, DocumentFilters.yearOf(null, LocalDate.of(2026, 1, 15)))
    }

    @Test
    fun `a receipt from last year is found by its own year`() {
        val receipt = facets(documentDate = LocalDate.of(2025, 6, 1))
        assertTrue(DocumentFilters.matches(receipt, DocumentFilter(year = 2025)))
        assertFalse(DocumentFilters.matches(receipt, DocumentFilter(year = 2026)))
    }

    @Test
    fun `kind, thing and year have to agree together`() {
        val warranty = facets(type = DocumentType.WARRANTY, itemId = 7L)

        assertTrue(
            DocumentFilters.matches(
                warranty,
                DocumentFilter(type = DocumentType.WARRANTY, itemId = 7L, year = 2025),
            ),
        )
        assertFalse(
            DocumentFilters.matches(
                warranty,
                DocumentFilter(type = DocumentType.WARRANTY, itemId = 8L),
            ),
        )
        assertFalse(
            DocumentFilters.matches(
                warranty,
                DocumentFilter(type = DocumentType.MANUAL, itemId = 7L),
            ),
        )
    }

    @Test
    fun `a filter with one dimension ignores the others`() {
        val manual = facets(type = DocumentType.MANUAL, itemId = 3L)
        assertTrue(DocumentFilters.matches(manual, DocumentFilter(itemId = 3L)))
        assertTrue(DocumentFilters.matches(manual, DocumentFilter(type = DocumentType.MANUAL)))
    }

    @Test
    fun `years are listed newest first without duplicates`() {
        assertEquals(
            listOf(2026, 2025, 2024),
            DocumentFilters.availableYears(listOf(2025, 2026, 2025, 2024)),
        )
    }
}

class DocumentMetaTest {

    @Test
    fun `the resolver's jpg alias is normalised`() {
        assertEquals("image/jpeg", DocumentMeta.normaliseMimeType("image/jpg", null))
    }

    @Test
    fun `a type the resolver cannot name is guessed from the extension`() {
        assertEquals("application/pdf", DocumentMeta.normaliseMimeType(null, "warranty.PDF"))
        assertEquals("image/heic", DocumentMeta.normaliseMimeType("application/octet-stream", "IMG_4021.HEIC"))
    }

    @Test
    fun `a type nobody can read is refused rather than stored`() {
        assertEquals(null, DocumentMeta.normaliseMimeType("text/plain", "notes.txt"))
        assertEquals(null, DocumentMeta.normaliseMimeType(null, null))
    }

    @Test
    fun `the copy gets an extension that matches its type`() {
        assertEquals("jpg", DocumentMeta.extensionFor("image/jpeg"))
        assertEquals("pdf", DocumentMeta.extensionFor("application/pdf"))
        assertEquals("heic", DocumentMeta.extensionFor("image/heic"))
        assertEquals("bin", DocumentMeta.extensionFor("application/zip"))
    }

    @Test
    fun `images and PDFs are told apart`() {
        assertTrue(DocumentMeta.isImage("image/png"))
        assertTrue(DocumentMeta.isPdf("application/pdf"))
        assertFalse(DocumentMeta.isPdf("image/png"))
        assertFalse(DocumentMeta.isImage("application/pdf"))
    }

    @Test
    fun `the supported set is the one the viewer can draw`() {
        assertTrue(DocumentMeta.isSupported("image/webp"))
        assertTrue(DocumentMeta.isSupported("application/pdf"))
        assertFalse(DocumentMeta.isSupported("video/mp4"))
    }
}
