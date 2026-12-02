package com.ariadne.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * The language the current page should draw in.
 *
 * Provided once, at the top of the app, from the stored setting. A `staticCompositionLocal`
 * rather than a plain parameter because it is read by dozens of leaf composables — a
 * `Label` inside a section inside a page — and threading it through every one of them
 * would have changed every function's signature to carry a value that never changes
 * while a screen is up.
 *
 * The default is English rather than an exception: previews, tests and the export
 * renderer compose pages without an app around them, and English is what they drew
 * before this existed.
 */
public val LocalLanguage = staticCompositionLocalOf<Language> { Language.English }

/** Shorthand for the common read: `val t = language(); Label(t.text(...), paper)`. */
@Composable
public fun language(): Language = LocalLanguage.current
