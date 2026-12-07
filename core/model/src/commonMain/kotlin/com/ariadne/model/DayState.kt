package com.ariadne.model

/**
 * The three states a day of a trip can be in, named once.
 *
 * "Settled", "closed" and "counted" were being used for each other, and the result
 * was an app that said `0 closed` on the timeline card, `SETTLED` on the row under
 * it, and `Today settled` on Home beside a Close Day button — three sentences, on
 * three pages, about a day that had nothing on it at all.
 *
 * So a day is now in exactly one of these:
 *
 *  - **Open** — the day has something on it, or it is today, and the person has not
 *    confirmed it. Money on it may still be a suggestion.
 *  - **Counted** — every kept photograph has a figure against it, or has been
 *    deliberately kept without one. There is nothing left to answer.
 *  - **Closed** — the person pressed Close Day. That is the only thing that makes a
 *    day closed, and it is the only one that cannot be undone by adding a receipt.
 *
 * Counted is not Closed: a day can be counted in the evening and closed at night, and
 * the app must be able to say which of the two it is looking at. Closed is not
 * Settled: "settled" is retired as a word on screen, because it meant whichever of
 * the other two the reader had in mind.
 */
public enum class DayState {
    /** Entries, or today, and not yet confirmed by the person. */
    Open,

    /** Every kept photograph has an amount, or was kept without one on purpose. */
    Counted,

    /** The person pressed Close Day. */
    Closed,
    ;

    public val label: String
        get() = when (this) {
            Open -> "Open"
            Counted -> "Counted"
            Closed -> "Closed"
        }
}

/**
 * A day's counts, in the three words the whole app uses: **kept**, **with amount**
 * and **waiting**.
 *
 * - *kept* is how many photographs the day holds. This is the number the shutter, the
 *   timeline row and the record all mean by "expenses", because a photograph is what
 *   the app actually keeps.
 * - *withAmount* is how many of those have a figure against them.
 * - *waiting* is how many do not: they are waiting on the person, and they are the
 *   only reason a badge is ever shown.
 *
 * "kept" and "waiting" add up to the kept count; there is no third bucket, and the
 * old habit of counting a photograph with no amount as an "unconverted amount" is
 * gone with it (that is what made Stats claim a rupee expense needed an exchange
 * rate).
 */
public data class DayCounts(
    public val kept: Int,
    public val withAmount: Int,
    public val waiting: Int,
) {
    /** "3 kept · 1 waiting" — the one sentence every page prints. */
    public val summary: String
        get() = when {
            kept == 0 -> "Nothing kept"
            waiting == 0 -> "$kept kept"
            else -> "$kept kept · $waiting waiting"
        }

    /** The same sentence for a single thing, used by the waiting badge. */
    public val waitingSentence: String
        get() = when (waiting) {
            0 -> "Nothing waiting"
            1 -> "1 photograph waiting for a figure"
            else -> "$waiting photographs waiting for a figure"
        }

    public companion object {
        public val Empty: DayCounts = DayCounts(0, 0, 0)

        /**
         * Count a day's captures.
         *
         * A photograph is *waiting* when it still asks for something — a figure, or a
         * second look at one — read from [entryStatusOf] so that this count and the
         * counts on the record and the closing pager are the same count. The
         * deliberately-blank entries are kept and are not waiting: a souvenir with no
         * price is finished business.
         */
        public fun of(captures: List<Capture>): DayCounts {
            var kept = 0
            var withAmount = 0
            var waiting = 0
            for (capture in captures) {
                kept++
                val status = entryStatusOf(capture)
                if (status.isPending) {
                    waiting++
                } else if (capture.hasAmount) {
                    withAmount++
                }
            }
            return DayCounts(kept, withAmount, waiting)
        }
    }
}

/**
 * Which of the [DayState]s a day is in.
 *
 * Only the person closes a day, so [closed] is the first question and the only way to
 * reach [DayState.Closed]. After that it is a question about the entries: a photograph
 * still asking for a figure leaves the day open, and a day whose photographs have all
 * been answered is counted. A day with nothing on it is open, whether it is today or a
 * Tuesday in the past — "nothing happened" is not the same fact as "this is finished".
 */
public fun dayStateOf(closed: Boolean, counts: DayCounts): DayState = when {
    closed -> DayState.Closed
    counts.waiting > 0 -> DayState.Open
    counts.kept > 0 -> DayState.Counted
    else -> DayState.Open
}

/**
 * The second line of the Home hero, in the app's own words.
 *
 * It never says "all settled" about an empty day, and it never says "closed" about a
 * day the person has not closed. What it says is what is on the day:
 *
 *  - nothing at all                     → "Nothing kept today"
 *  - three photographs, one still blank → "2 kept · 1 waiting"
 *  - closed with Close Day              → "Day closed · 3 kept"
 */
/**
 * What the day's line says, as parts rather than as a sentence.
 *
 * The model knows which of the four states the day is in; it does not know the words.
 * A sentence built here would be English inside a translated page — the one line of
 * Home that stayed monolingual while everything around it did not — so the page asks
 * for [parts] and writes the line in the reader's language.
 */
public data class DayLineParts(
    public val counts: DayCounts,
    public val closed: Boolean,
    public val counted: Boolean,
    public val nothingToday: Boolean,
)

public fun homeDayLineParts(state: DayState, counts: DayCounts, isToday: Boolean = true): DayLineParts = DayLineParts(
    counts = counts,
    closed = state == DayState.Closed,
    counted = state == DayState.Counted,
    nothingToday = counts.kept == 0 && isToday,
)

/** The English rendering, kept for tests and for anything that has no language to ask. */
public fun homeDayLine(
    state: DayState,
    counts: DayCounts,
    isToday: Boolean = true,
): String {
    val parts = homeDayLineParts(state, counts, isToday)
    return when {
        parts.closed && counts.kept == 0 -> "Day closed · nothing kept"
        parts.closed -> "Day closed · ${counts.kept} kept"
        counts.kept == 0 -> if (isToday) "Nothing kept today" else "Nothing kept"
        parts.counted -> "${counts.kept} kept · nothing waiting"
        else -> "${counts.kept - counts.waiting} kept · ${counts.waiting} waiting"
    }
}
