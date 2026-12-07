package com.ariadne.app

/**
 * The one place a page asks for a word.
 *
 * Three rules, and they are the whole design:
 *
 * 1. **Never `String.format`.** These are hand-written translations, not printf
 *    templates: a `%s` in a Korean string that a translator moved to the front is a
 *    crash, and the Kotlin formatter would happily produce it. `{name}` placeholders are
 *    substituted here, in one pass, and `tools/i18n/build.py` refuses a catalogue whose
 *    placeholders do not match English.
 *
 * 2. **Counts pick a form, the sentence does not.** English `1 entry` / `2 entries` is
 *    two keys; Japanese and Chinese use one. Both are in the catalogue as their own
 *    keys, so a language that has no singular simply repeats the plain form — which is
 *    correct grammar, not a missing translation.
 *
 * 3. **A page never sees an enum.** `text(AppTextKey.X)` is the only entry point a
 *    screen needs, and an unknown key or language falls back to English text rather than
 *    to a blank label.
 *
 * This file deliberately imports nothing from Compose. The `CompositionLocal` that
 * carries a language down the tree is one line in `LanguageLocal.kt`, because the
 * adversarial gate compiles *this* file and runs its tests with a JDK and no Compose —
 * so the substitution and fallback rules are tested on every pull request rather than
 * only in the Gradle legs.
 */
public fun interface Language {
    public fun text(key: AppTextKey): String

    /** Translate an existing English interface label when it has a catalogue entry. */
    public fun text(source: String): String = AppTextKey.entries
        .firstOrNull { AppCopy.text("en", it).equals(source, ignoreCase = true) }
        ?.let { text(it) }
        ?: source

    /** The same sentence with its `{name}` holes filled. */
    public fun text(key: AppTextKey, vararg values: Pair<String, Any?>): String =
        fill(text(key), values)

    /** `one` when [count] is exactly 1 and `many` otherwise — the two catalogue keys. */
    public fun count(
        count: Int,
        one: AppTextKey,
        many: AppTextKey,
        vararg values: Pair<String, Any?>,
    ): String = text(
        if (count == 1) one else many,
        *(if (values.isEmpty()) arrayOf<Pair<String, Any?>>("count" to count) else values),
    )

    public companion object {
        /** Template holes that are always whole numbers where they are filled. */
        private val Counted = setOf("count", "line", "index", "digit")
        private val Placeholder = Regex("\\{([A-Za-z][A-Za-z0-9]*)\\}")

        private data class SourceTemplate(
            val key: AppTextKey,
            val pattern: String,
            val holes: List<String>,
            val literal: Int,
            val anchor: String,
        ) {
            val regex: Regex by lazy { Regex(pattern, RegexOption.IGNORE_CASE) }
        }

        private val exactAppSourceKeys: Map<String, AppTextKey> by lazy {
            val keys = mutableMapOf<String, AppTextKey>()
            for (key in AppTextKey.entries) {
                val source = AppCopy.text("en", key).lowercase()
                if (source !in keys) keys[source] = key
            }
            keys
        }

        private val exactSetupSourceKeys: Map<String, SetupText> by lazy {
            val keys = mutableMapOf<String, SetupText>()
            for (key in SetupText.entries) {
                val source = OnboardingCopy.text("en", key).lowercase()
                if (source !in keys) keys[source] = key
            }
            keys
        }

        private val sourceTemplates: List<SourceTemplate> by lazy {
            AppTextKey.entries.mapNotNull { key ->
                val template = AppCopy.text("en", key)
                val holes = Placeholder.findAll(template).toList()
                if (holes.isEmpty()) return@mapNotNull null

                val literals = mutableListOf<String>()
                val pattern = buildString {
                    append('^')
                    var cursor = 0
                    holes.forEach { hole ->
                        val literal = template.substring(cursor, hole.range.first)
                        literals += literal
                        append(Regex.escape(literal))
                        append("(.+?)")
                        cursor = hole.range.last + 1
                    }
                    val suffix = template.substring(cursor)
                    literals += suffix
                    append(Regex.escape(suffix))
                    append('$')
                }
                val anchor = literals
                    .filter { literal -> literal.any(Char::isLetter) }
                    .maxByOrNull(String::length)
                    ?: return@mapNotNull null

                SourceTemplate(
                    key = key,
                    pattern = pattern,
                    holes = holes.map { it.groupValues[1] },
                    literal = literals.sumOf(String::length),
                    anchor = anchor,
                )
            }
        }

        /** English only, for tests and for the pages that run before a language exists. */
        public val English: Language = Language { key -> AppCopy.text("en", key) }

        public fun of(tag: String): Language {
            val resolved = AppCopy.language(tag)
            return object : Language {
                override fun text(key: AppTextKey): String = AppCopy.text(resolved, key)

                override fun text(source: String): String {
                    val sourceKey = source.lowercase()
                    val exactKey = exactAppSourceKeys[sourceKey]
                    if (exactKey != null) return text(exactKey)

                    // Preserve values in familiar sentences such as "5 days" and
                    // "3 waiting" while translating the surrounding interface copy.
                    // A template made only of holes and spaces ("{day} {month} {year}")
                    // fits any line with two spaces in it, so it never claims one:
                    // a template must bring a word of its own. Of those that fit,
                    // the one with the most words of its own wins, and a hole that
                    // swallows a sentence break is prose, not a value.
                    var bestKey: AppTextKey? = null
                    var bestValues: Array<Pair<String, String>>? = null
                    var bestLiteral = 0
                    for (candidate in sourceTemplates) {
                        if (
                            candidate.literal <= bestLiteral ||
                            candidate.literal + candidate.holes.size > source.length ||
                            !source.contains(candidate.anchor, ignoreCase = true)
                        ) {
                            continue
                        }
                        val match = candidate.regex.matchEntire(source) ?: continue
                        if ((1..candidate.holes.size).any { ". " in match.groupValues[it] }) continue
                        // A counted hole is a number at every call site; prose that
                        // merely ends in "days" is not a count of anything.
                        if (candidate.holes.withIndex().any { (index, hole) ->
                                hole in Counted && !match.groupValues[index + 1].all { it.isDigit() }
                            }
                        ) {
                            continue
                        }
                        bestKey = candidate.key
                        bestValues = candidate.holes.mapIndexed { index, hole ->
                            hole to match.groupValues[index + 1]
                        }.toTypedArray()
                        bestLiteral = candidate.literal
                    }
                    if (bestKey != null && bestValues != null) {
                        return fill(AppCopy.text(resolved, bestKey), bestValues)
                    }

                    val setupKey = exactSetupSourceKeys[sourceKey]
                    return setupKey?.let { OnboardingCopy.text(resolved, it) } ?: source
                }
            }
        }

        /**
         * Substitute `{name}` in one pass.
         *
         * Deliberately not `replace("{a}", b)` in sequence: a value that itself contains
         * `{b}` would then be substituted again, and a merchant called `{count}` typed by
         * a person would rewrite the sentence around it. One pass, one lookup.
         */
        public fun fill(template: String, values: Array<out Pair<String, Any?>>): String {
            if (values.isEmpty() || '{' !in template) return template
            val byName = values.toMap()
            val out = StringBuilder(template.length + 16)
            var i = 0
            while (i < template.length) {
                val open = template.indexOf('{', i)
                val close = if (open < 0) -1 else template.indexOf('}', open + 1)
                if (open < 0 || close < 0) {
                    out.append(template, i, template.length)
                    break
                }
                out.append(template, i, open)
                val name = template.substring(open + 1, close)
                if (byName.containsKey(name)) {
                    out.append(valueText(byName[name]))
                } else {
                    // Leave an unknown placeholder exactly as written: a visible `{day}`
                    // in a screenshot is a bug report, a silently dropped one is not.
                    out.append(template, open, close + 1)
                }
                i = close + 1
            }
            return out.toString()
        }

        /** Numbers without a locale that would inject separators a cipher field cannot take. */
        private fun valueText(value: Any?): String = when (value) {
            null -> ""
            is Long, is Int, is Short, is Byte -> value.toString()
            else -> value.toString()
        }
    }
}


/** The key a stored category is drawn by. A category is data; its label is a word. */
/** The catalogue key for a payment method's name; the enum's own `label` stays English. */
public fun paymentMethodKey(method: com.ariadne.model.PaymentMethod): AppTextKey = when (method) {
    com.ariadne.model.PaymentMethod.CASH -> AppTextKey.PaymentCash
    com.ariadne.model.PaymentMethod.CARD -> AppTextKey.PaymentCard
}

public fun categoryKey(category: com.ariadne.model.Category): AppTextKey = when (category) {
    com.ariadne.model.Category.Food -> AppTextKey.CategoryFood
    com.ariadne.model.Category.Transport -> AppTextKey.CategoryTransport
    com.ariadne.model.Category.Lodging -> AppTextKey.CategoryLodging
    com.ariadne.model.Category.Shopping -> AppTextKey.CategoryShopping
    com.ariadne.model.Category.Entertainment -> AppTextKey.CategoryEntertainment
    com.ariadne.model.Category.Other -> AppTextKey.CategoryOther
    com.ariadne.model.Category.Tickets -> AppTextKey.CategoryTickets
}

/** The key a report window is drawn by. */
public fun windowKey(window: StatsWindow): AppTextKey = when (window) {
    StatsWindow.SEVEN_DAYS -> AppTextKey.WindowSeven
    StatsWindow.THIRTY_DAYS -> AppTextKey.WindowThirty
    StatsWindow.ALL -> AppTextKey.WindowAll
}

private val MonthKeys = listOf(
    AppTextKey.DateJan, AppTextKey.DateFeb, AppTextKey.DateMar, AppTextKey.DateApr,
    AppTextKey.DateMay, AppTextKey.DateJun, AppTextKey.DateJul, AppTextKey.DateAug,
    AppTextKey.DateSep, AppTextKey.DateOct, AppTextKey.DateNov, AppTextKey.DateDec,
)

private val WeekdayKeys = listOf(
    AppTextKey.DateMon, AppTextKey.DateTue, AppTextKey.DateWed, AppTextKey.DateThu,
    AppTextKey.DateFri, AppTextKey.DateSat, AppTextKey.DateSun,
)

/** The key a month's short name is drawn by, `month` being 1 for January. */
public fun monthKey(month: Int): AppTextKey = MonthKeys[(month - 1).coerceIn(0, 11)]

/** The key a weekday's short name is drawn by, `isoWeekday` being 1 for Monday. */
public fun weekdayKey(isoWeekday: Int): AppTextKey = WeekdayKeys[(isoWeekday - 1).coerceIn(0, 6)]
