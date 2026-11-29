package com.ariadne.design

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import ariadne.core.design.generated.resources.Res
import ariadne.core.design.generated.resources.manual_travel_footer
import org.jetbrains.compose.resources.painterResource

/** Skyline extracted from the user's supplied manual-entry design reference, with paper made transparent. */
@Composable
public fun ManualTravelFooterArtwork(paper: Paper, modifier: Modifier = Modifier) {
    Image(painterResource(Res.drawable.manual_travel_footer), contentDescription = null,
        modifier = modifier, colorFilter = ColorFilter.tint(paper.blue), contentScale = ContentScale.FillWidth)
}
