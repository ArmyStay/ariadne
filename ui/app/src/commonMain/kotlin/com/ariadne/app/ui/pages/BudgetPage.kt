package com.ariadne.app.ui.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ariadne.app.AppModel
import com.ariadne.app.AppUiState
import com.ariadne.app.Route
import com.ariadne.app.displayTitle
import com.ariadne.design.Action
import com.ariadne.design.Body
import com.ariadne.design.Bone
import com.ariadne.design.Glyph
import com.ariadne.design.Icon
import com.ariadne.design.Leaf
import com.ariadne.design.MarkHead
import com.ariadne.design.Money as MoneyText
import com.ariadne.design.OutlineAction
import com.ariadne.design.Page
import com.ariadne.design.PageTitle
import com.ariadne.design.Paper
import com.ariadne.design.RowTitle
import com.ariadne.design.Rule
import com.ariadne.design.tap
import com.ariadne.model.Money
import com.ariadne.model.PaceScope
import com.ariadne.model.dailyPace
import com.ariadne.model.elapsedDays

/**
 * The trip's fence: one field, one sentence, one way out.
 *
 * Home has a "Set a budget" button when the trip has none, and Stats' pace card has
 * the same one, so the editor has to exist somewhere both can reach. It is a page
 * rather than a sheet because a budget is a decision about the whole trip, not a
 * transient edit — and because a sheet over Home would have to cover the figure it
 * is about.
 *
 * The copy does the explaining. A budget in this app is a fence to notice, never a
 * limit the app enforces: nothing is refused when it is passed, and the pace above
 * it is the honest comparison.
 */
@Composable
public fun BudgetPage(state: AppUiState, model: AppModel, paper: Paper, wide: Boolean) {
    val trip = state.trip
    val currency = trip?.baseCurrency ?: com.ariadne.model.CurrencyCode.of(state.homeCurrency)
    var text by rememberSaveable(trip?.id) {
        mutableStateOf(
            trip?.budgetMinor?.takeIf { it > 0L }
                ?.let { Money.ofMinor(it).format(currency, grouping = false) }
                .orEmpty(),
        )
    }

    Page(paper, wide) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = if (wide) Bone.MarginWide else Bone.Margin, vertical = 22.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                BackButton(paper = paper, description = "Back from the budget", onClick = { model.back() })
                Spacer(Modifier.weight(1f))
            }
            Spacer(Modifier.height(18.dp))
            val budgetSet = trip?.budgetMinor.let { it != null && it > 0L }
            PageTitle(
                if (budgetSet) "Change the budget" else "Set a budget",
                paper,
                size = if (wide) 46.sp else 36.sp,
            )
            Spacer(Modifier.height(8.dp))
            Body(
                "A fence, not a lock. Ariadne never refuses an expense because of it; " +
                    "it shows you where the trip stands against it and lets you decide.",
                paper,
                color = paper.inkSoft,
                size = 14.sp,
                lineHeight = 21.sp,
            )

            if (trip == null) {
                Spacer(Modifier.height(24.dp))
                Body("There is no trip to budget for yet.", paper, color = paper.inkSoft, size = 14.sp)
                Spacer(Modifier.height(18.dp))
                Action("Open the register", paper, { model.go(Route.Trips) }, accent = true)
                return@Column
            }

            Spacer(Modifier.height(24.dp))
            Leaf(paper = paper, inset = 18.dp, radius = Bone.RadiusMedium) {
                RowTitle(trip.displayTitle(), paper, size = 18.sp)
                Spacer(Modifier.height(2.dp))
                Body("In ${currency.code}", paper, color = paper.inkSoft, size = 12.sp)
                Spacer(Modifier.height(14.dp))
                Rule(paper, color = paper.edge)
                Spacer(Modifier.height(14.dp))
                RowTitle("The fence, in ${currency.code}", paper, size = 13.sp, color = paper.inkSoft)
                Spacer(Modifier.height(6.dp))
                androidx.compose.foundation.text.BasicTextField(
                    value = text,
                    onValueChange = { text = it.filter { char -> char.isDigit() || char == '.' }.take(12) },
                    singleLine = true,
                    textStyle = androidx.compose.ui.text.TextStyle(
                        fontFamily = Bone.Sans,
                        fontSize = 26.sp,
                        color = paper.ink,
                        fontFeatureSettings = "tnum",
                    ),
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(paper.blue),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { contentDescription = "The budget, in ${currency.code}" },
                )
                if (!trip.isClosed) {
                    Spacer(Modifier.height(8.dp))
                    Body(
                        "A fence can be set at any point in a trip; it does not have to be there on the first day.",
                        paper,
                        color = paper.inkFaint,
                        size = 12.sp,
                        lineHeight = 17.sp,
                    )
                }
                Spacer(Modifier.height(10.dp))
                Body(
                    "Leave it blank for no fence. A trip without one is still a trip — " +
                        "it just stops comparing itself to a line you never drew.",
                    paper,
                    color = paper.inkFaint,
                    size = 12.sp,
                    lineHeight = 18.sp,
                )
            }

            if (!trip.isClosed) {
                Spacer(Modifier.height(20.dp))
                Action("Save the budget", paper, {
                    model.editTripBudget(text)
                    model.back()
                }, accent = true)
                Spacer(Modifier.height(10.dp))
                OutlineAction("Cancel", paper, { model.back() })
            } else {
                Spacer(Modifier.height(16.dp))
                Body(
                    "This trip is closed, so its fence is fixed with the rest of the record.",
                    paper,
                    color = paper.inkFaint,
                    size = 12.sp,
                    lineHeight = 18.sp,
                )
            }

            // What the fence does *not* change: the same arithmetic the pages use.
            Spacer(Modifier.height(28.dp))
            MarkHead("While you are here", paper, topGap = 4.dp)
            val scope = PaceScope.Trip(trip.startDate, trip.endDate)
            val today = state.today ?: trip.startDate
            Leaf(paper = paper, inset = 16.dp, radius = Bone.RadiusMedium) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        RowTitle("Daily pace", paper, size = 17.sp)
                        Spacer(Modifier.height(2.dp))
                        Body(
                            "Spent so far, over the ${elapsedDays(scope, today)} " +
                                "${if (elapsedDays(scope, today) == 1) "day" else "days"} this trip has run.",
                            paper,
                            color = paper.inkSoft,
                            size = 12.sp,
                            lineHeight = 17.sp,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    MoneyText(
                        Money.ofMinor(dailyPace(state.tripTotalMinor, scope, today)).formatWithSymbol(currency),
                        paper,
                        size = 16.sp,
                        color = paper.ink,
                    )
                }
            }
            Spacer(Modifier.height(60.dp))
        }
    }
}

/**
 * The one way back: a 44dp circular outlined arrow, top-left.
 *
 * Every page in the book now carries exactly this control and no other, which is why
 * a "BACK TO PREFERENCES" label could appear on a photograph opened from a day: there
 * is no longer a back control that has to be told where it came from. The words a
 * screen reader hears name the consequence, not the arrow.
 */
@Composable
internal fun BackButton(
    paper: Paper,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(paper.raised, CircleShape)
            .border(Bone.Hairline, paper.edge, CircleShape)
            .tap(description) { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Icon(Glyph.Back, paper, size = 20.dp)
    }
}
