package com.ariadne.design

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.text.font.FontFamily
import ariadne.core.design.generated.resources.Res
import ariadne.core.design.generated.resources.onboarding_arabic
import ariadne.core.design.generated.resources.onboarding_chinese
import ariadne.core.design.generated.resources.onboarding_devanagari
import ariadne.core.design.generated.resources.onboarding_japanese
import ariadne.core.design.generated.resources.onboarding_korean
import ariadne.core.design.generated.resources.onboarding_tamil
import org.jetbrains.compose.resources.Font

/** Only provided around onboarding. Existing app typography is unchanged. */
public val LocalReadingTypeface = compositionLocalOf<FontFamily?> { null }

/** Bundled subsets cover setup copy; not general-purpose fonts for personal trip text. */
@Composable
public fun OnboardingTypeface(language: String): FontFamily = when (language) {
    "ar" -> FontFamily(Font(Res.font.onboarding_arabic))
    "ta" -> FontFamily(Font(Res.font.onboarding_tamil))
    "hi" -> FontFamily(Font(Res.font.onboarding_devanagari))
    "ja" -> FontFamily(Font(Res.font.onboarding_japanese))
    "ko" -> FontFamily(Font(Res.font.onboarding_korean))
    "zh-Hans" -> FontFamily(Font(Res.font.onboarding_chinese))
    else -> Bone.Sans
}
