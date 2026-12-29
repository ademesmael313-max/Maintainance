package com.upkeep.app.core.model

/** Where a document came from. Kept so the vault can explain itself and so imports can differ. */
enum class DocumentSource {
    /** ML Kit Document Scanner: cropped, deskewed, usually a multi-page PDF. */
    SCANNER,

    /** The system photo picker: one photograph of a receipt. */
    PHOTO,

    /** The system file picker: an image or PDF the user already had. */
    FILE,
}
