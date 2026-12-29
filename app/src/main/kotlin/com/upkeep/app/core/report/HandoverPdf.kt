package com.upkeep.app.core.report

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import java.io.ByteArrayOutputStream

/**
 * Draws [ReportSection]s into a PDF with the platform's own [PdfDocument].
 *
 * No library, no web view, no template engine: an A4 page, three text styles and a wrapper.
 * The composer has already decided every line; this only decides where the line breaks and when
 * a page runs out — which is the split that makes the wording testable on the JVM and leaves
 * this file with nothing to guess.
 */
object HandoverPdf {

    private const val PAGE_WIDTH = 595 // A4 at 72 dpi
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 48f
    private const val CONTENT_WIDTH = PAGE_WIDTH - 2 * MARGIN

    fun render(sections: List<ReportSection>): ByteArray {
        val document = PdfDocument()
        val renderer = Renderer(document)

        sections.forEach { section ->
            renderer.section(section.title)
            section.lines.forEach { line -> renderer.line(line) }
        }

        return renderer.finish()
    }

    private class Renderer(private val document: PdfDocument) {

        private val titlePaint = Paint().apply {
            isAntiAlias = true
            textSize = 18f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            color = android.graphics.Color.BLACK
        }

        private val sectionPaint = Paint().apply {
            isAntiAlias = true
            textSize = 13f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            color = android.graphics.Color.rgb(26, 26, 26)
        }

        private val bodyPaint = Paint().apply {
            isAntiAlias = true
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            color = android.graphics.Color.rgb(40, 40, 40)
        }

        private val rulePaint = Paint().apply {
            isAntiAlias = false
            strokeWidth = 0.6f
            color = android.graphics.Color.rgb(190, 190, 190)
        }

        private var page: PdfDocument.Page? = null
        private lateinit var canvas: Canvas
        private var y = MARGIN
        private var pageNumber = 0

        private val bottom = PAGE_HEIGHT - MARGIN

        private fun newPage() {
            page?.let { open -> document.finishPage(open) }
            pageNumber += 1
            val info = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            val opened = document.startPage(info)
            page = opened
            canvas = opened.canvas
            y = MARGIN
        }

        private fun ensure(space: Float) {
            if (y + space > bottom) newPage()
        }

        fun section(title: String) {
            if (page == null) newPage()
            ensure(sectionPaint.textSize * 2.4f)
            y += if (pageNumber == 1) 6f else 18f
            canvas.drawText(title, MARGIN, y, sectionPaint)
            y += 6f
            canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, rulePaint)
            y += sectionPaint.textSize
        }

        fun line(text: String) {
            if (page == null) newPage()
            if (text.isEmpty()) {
                y += bodyPaint.textSize
                return
            }
            wrap(text)
        }

        /** Break the line to the content width and let the page break fall where it must. */
        private fun wrap(text: String) {
            var remaining = text
            val spacing = bodyPaint.fontSpacing
            while (remaining.isNotEmpty()) {
                val fitting = bodyPaint.breakText(remaining, true, CONTENT_WIDTH, null)
                val take = if (fitting <= 0) remaining.length else fitting
                val chunk = remaining.substring(0, take)
                ensure(spacing)
                canvas.drawText(chunk.trimEnd(), MARGIN, y, bodyPaint)
                y += spacing
                remaining = remaining.substring(take).trimStart()
            }
        }

        fun finish(): ByteArray {
            page?.let { open -> document.finishPage(open) }
            page = null
            val output = ByteArrayOutputStream()
            document.writeTo(output)
            document.close()
            return output.toByteArray()
        }
    }
}
