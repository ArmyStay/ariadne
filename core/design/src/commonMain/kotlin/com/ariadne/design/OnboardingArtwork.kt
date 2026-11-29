package com.ariadne.design

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import ariadne.core.design.generated.resources.Res
import ariadne.core.design.generated.resources.onboarding_wing
import ariadne.core.design.generated.resources.onboarding_window
import ariadne.core.design.generated.resources.onboarding_landmarks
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
