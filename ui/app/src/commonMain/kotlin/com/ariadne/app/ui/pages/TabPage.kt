package com.ariadne.app.ui.pages

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ariadne.app.language
import com.ariadne.design.Bone
import com.ariadne.design.ScrollRail
import com.ariadne.design.Page
import com.ariadne.design.Paper


/**
 * Wraps every tab view in the same page furniture.
 *
 * The shell is the grid from `:core:design`: a hanging rail on the left for dates
 * and figures, the measure-bounded column on the right. On a phone the rail folds
 * away and the same content is one column at 24dp margins.
 */
@Composable
internal fun TabPage(
    paper: Paper,
    wide: Boolean,
    railDocked: Boolean,
    onToggleRail: () -> Unit,
    rail: (@Composable ColumnScope.() -> Unit)? = null,
    backdrop: (@Composable () -> Unit)? = null,
    // A sheet that belongs to the page but not to its scroller: it covers the page,
    // not the bottom bar, so the four destinations stay where they are.
    overlay: (@Composable BoxScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        Page(
            paper,
            wide,
            railDocked = railDocked,
            onToggleRail = onToggleRail,
            rail = rail,
            backdrop = backdrop,
        ) {
            val scroll = rememberScrollState()
            if (wide) {
                Row(Modifier.fillMaxWidth()) {
                    Column(
                        Modifier
                            .weight(1f)
                            .verticalScroll(scroll)
                            .padding(bottom = Bone.DockClearance),
                    ) { content() }
                    Box(Modifier.fillMaxHeight().padding(start = 10.dp)) {
                        ScrollRail(scroll, paper, Modifier.fillMaxHeight().offset(x = 4.dp))
                    }
                }
            } else {
                Box(Modifier.fillMaxWidth()) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .verticalScroll(scroll)
                            .padding(bottom = Bone.DockClearance),
                    ) { content() }
                    ScrollRail(
                        scroll,
                        paper,
                        Modifier.align(Alignment.TopEnd).fillMaxHeight().offset(x = Bone.Margin),
                        showTrack = wide,
                    )
                }
            }
        }
        // Outside `Page`, so the sheet is a sibling of the page rather than a child of
        // its content column: it draws over the scroller and stays put.
        if (overlay != null) overlay()
    }
}


/**
 * The four destinations in the bottom bar, as single views.
 *
 * They are not "screens" in the routed sense — the routed pages (a trip, a day,
 * the card) still sit on top of these. Each one is a scroller with a headline, a
 * figure and a list, in the reference's language: white panels on paper, hairline
 * rules, tracked-out labels, one blue action.
 */

// ── 1. Home ─────────────────────────────────────────────────────────────────