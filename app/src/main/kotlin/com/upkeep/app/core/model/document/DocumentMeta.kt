package com.upkeep.app.core.model.document

/**
 * What the app knows about a file type without touching the file. Pure, so the awkward cases
 * (a picker that reports `application/octet-stream`, a HEIC photo, a PDF with no extension)
 * are testable on the JVM.
 */
object DocumentMeta {

    /** Every type the app can store and draw. Anything else is refused at pick time. */
    val IMAGE_MIME_TYPES: Set<String> = setOf(
        "image/jpeg",
        "image/jpg",
        "image/png",
        "image/webp",
        "image/heic",
        "image/heif",
        "image/avif",
    )

    const val PDF_MIME_TYPE = "application/pdf"

    fun isSupported(mimeType: String?): Boolean = normaliseMimeType(mimeType, null) != null

    fun isImage(mimeType: String?): Boolean = normaliseMimeType(mimeType, null)?.startsWith("image/") == true

    fun isPdf(mimeType: String?): Boolean = normaliseMimeType(mimeType, null) == PDF_MIME_TYPE

    /**
     * The type to store: the resolver's answer when it is one we support, otherwise a guess
     * from the file name, otherwise null (the caller refuses the file rather than storing
     * something it cannot display).
     */
    fun normaliseMimeType(mimeType: String?, fileName: String?): String? {
        val reported = mimeType?.trim()?.lowercase()?.substringBefore(';')?.trim()
        when {
            reported == "image/jpg" -> return "image/jpeg"
            reported != null && (reported in IMAGE_MIME_TYPES || reported == PDF_MIME_TYPE) ->
                return if (reported == "image/heif") "image/heic" else reported
        }
        return fromFileName(fileName)
    }

    /** A guess from the extension, used only when the resolver could not say. */
    fun fromFileName(fileName: String?): String? {
        val extension = fileName
            ?.substringAfterLast('/')
            ?.substringAfterLast('.', "")
            ?.lowercase()
            ?.trim()
        return when (extension) {
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "heic" -> "image/heic"
            "heif" -> "image/heic"
            "avif" -> "image/avif"
            "pdf" -> PDF_MIME_TYPE
            else -> null
        }
    }

    /** The extension to give the copy in private storage. */
    fun extensionFor(mimeType: String?): String = when (normaliseMimeType(mimeType, null)) {
        "image/jpeg" -> "jpg"
        "image/png" -> "png"
        "image/webp" -> "webp"
        "image/heic" -> "heic"
        "image/avif" -> "avif"
        PDF_MIME_TYPE -> "pdf"
        else -> "bin"
    }

    /** A cheap, human label for a file that has neither a store name nor a note. */
    fun fallbackName(mimeType: String?, id: Long): String {
        val prefix = if (isPdf(mimeType)) "PDF" else "Image"
        return "$prefix $id"
    }
}
