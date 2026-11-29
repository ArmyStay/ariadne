package com.ariadne.design

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import ariadne.core.design.generated.resources.Res
import ariadne.core.design.generated.resources.onboarding_wing
import ariadne.core.design.generated.resources.onboarding_window
import ariadne.core.design.generated.resources.onboarding_landmarks
import ariadne.core.design.generated.resources.onboarding_icon_suitcase
import ariadne.core.design.generated.resources.onboarding_icon_pin
import ariadne.core.design.generated.resources.onboarding_icon_calendar
import ariadne.core.design.generated.resources.onboarding_icon_currency
import ariadne.core.design.generated.resources.onboarding_icon_coins
import ariadne.core.design.generated.resources.onboarding_feature_spending
import ariadne.core.design.generated.resources.onboarding_feature_wallet
import ariadne.core.design.generated.resources.onboarding_feature_insights
import org.jetbrains.compose.resources.painterResource

/** Decorative crops of the user's design references. No controls or OS chrome are baked in. */
@Composable
public fun OnboardingWing(modifier: Modifier = Modifier) {
    Image(painterResource(Res.drawable.onboarding_wing), null, modifier, contentScale = ContentScale.FillBounds)
}
@Composable
public fun OnboardingWindow(modifier: Modifier = Modifier) {
    Image(painterResource(Res.drawable.onboarding_window), null, modifier, contentScale = ContentScale.FillBounds)
}
@Composable
public fun OnboardingLandmarks(modifier: Modifier = Modifier) {
    Image(painterResource(Res.drawable.onboarding_landmarks), null, modifier, contentScale = ContentScale.FillBounds)
}

/** Isolated decorative glyphs from the form reference; labels and hit targets remain live UI. */
@Composable
public fun OnboardingFormIcon(glyph: Glyph, coins: Boolean = false, modifier: Modifier = Modifier) {
    val asset = when {
        coins -> Res.drawable.onboarding_icon_coins
        glyph == Glyph.Trip -> Res.drawable.onboarding_icon_suitcase
        glyph == Glyph.Place -> Res.drawable.onboarding_icon_pin
        glyph == Glyph.Date -> Res.drawable.onboarding_icon_calendar
        else -> Res.drawable.onboarding_icon_currency
    }
    Image(painterResource(asset), null, modifier, contentScale = ContentScale.Fit)
}

@Composable
public fun OnboardingBenefitIcon(index: Int, paper: Paper, modifier: Modifier = Modifier) {
    val asset = when(index) { 0 -> Res.drawable.onboarding_feature_spending
        1 -> Res.drawable.onboarding_feature_wallet; else -> Res.drawable.onboarding_feature_insights }
    Image(painterResource(asset), null, modifier, colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(paper.blue), contentScale = ContentScale.Fit)
}
