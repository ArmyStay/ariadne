package com.ariadne.app

/** Synchronous compatibility accessor for the catalogue-backed interface copy. */
public object AppCopy {
    public fun language(tag: String): String = AppCopyCatalogues.language(tag)
    public fun text(language: String, key: AppTextKey): String = AppCopyCatalogues.text(language, key)
    public fun coverage(language: String): Int = AppCopyCatalogues.coverage(language)
}
