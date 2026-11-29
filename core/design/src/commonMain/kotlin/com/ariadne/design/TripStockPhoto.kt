package com.ariadne.design

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import ariadne.core.design.generated.resources.Res
import ariadne.core.design.generated.resources.trip_stock_00
import ariadne.core.design.generated.resources.trip_stock_01
import ariadne.core.design.generated.resources.trip_stock_02
import ariadne.core.design.generated.resources.trip_stock_03
import ariadne.core.design.generated.resources.trip_stock_04
import ariadne.core.design.generated.resources.trip_stock_05
import ariadne.core.design.generated.resources.trip_stock_06
import ariadne.core.design.generated.resources.trip_stock_07
import ariadne.core.design.generated.resources.trip_stock_08
import ariadne.core.design.generated.resources.trip_stock_09
import org.jetbrains.compose.resources.painterResource

private val TripCovers = listOf(
    Res.drawable.trip_stock_00, Res.drawable.trip_stock_01, Res.drawable.trip_stock_02,
    Res.drawable.trip_stock_03, Res.drawable.trip_stock_04, Res.drawable.trip_stock_05,
    Res.drawable.trip_stock_06, Res.drawable.trip_stock_07, Res.drawable.trip_stock_08,
    Res.drawable.trip_stock_09,
)

/** Decorative stock, never represented as the traveller's destination or receipt photo. */
@Composable
public fun TripStockPhoto(slot: Int, modifier: Modifier = Modifier) {
    Image(painterResource(TripCovers[((slot % TripCovers.size) + TripCovers.size) % TripCovers.size]),
        contentDescription = null, modifier = modifier, contentScale = ContentScale.Crop)
}
