package com.ariadne.fx

import com.ariadne.model.CurrencyCode
import com.ariadne.model.LocalDay
import com.ariadne.model.Rate

/**
 * Where a rate comes from, when the device can reach the network at all.
 *
 * An interface with one method rather than an HTTP client in here, for three
 * reasons: the policy below is testable without a server, the platform supplies
 * the transport (Android's `HttpURLConnection` in `:app:android`), and the shared
 * module never grows a dependency it does not need. `get` returns null for every
 * kind of failure — no signal, a 500, a captive portal's HTML — because a rate
 * that cannot be fetched is not an error the traveller should be shown twice.
 */
public interface RateSource {
    public suspend fun get(url: String): String?
}

/**
 * Reads frankfurter.dev, the free no-key rate feed.
 *
 * Two versions of the same provider, and the version is the point.
 *
 * The `v1` endpoint at `api.frankfurter.app` publishes **thirty** currencies — the
 * European Central Bank's reference set — and silently ignores any quote it does not
 * know. Asking it for `INR → LKR` does not fail; it answers `200 OK` with a `rates`
 * object that does not mention LKR. That is how a trip in Sri Lanka ends up with no
 * rate and no error, and how "Update rates" can be pressed on a list of forty
 * currencies and save five.
 *
 * `v2` at `api.frankfurter.dev` publishes two hundred and nineteen, from a hundred
 * and twelve central banks, and answers with one flat row per pair:
 *
 * ```json
 * [{"date":"2026-12-01","base":"INR","quote":"LKR","rate":3.6093}]
 * ```
 *
 * There is no `amount`, no nesting, and no base row echoed back. A pair the provider
 * does not price is absent from the array, which is the honest answer and the one the
 * UI can print.
 *
 * Parsed by hand rather than with a serialization plugin: this module is a pure Kotlin
 * library with no compiler plugin and no reflection, the shape is four fields, and a
 * hand parser that returns null on anything unexpected is easier to prove correct here
 * than a plugin this sandbox cannot compile. It is deliberately strict — a body it does
 * not fully understand yields no rates — with one exception that is a fact rather than a
 * guess: rows for another base, or for the base itself, are *skipped*, because the
 * provider may answer a multi-quote request with more than was asked for.
 */
public object Frankfurter {

    private const val HOST = "https://api.frankfurter.dev"
    private const val VERSION = "/v2"

    private val ALLOWED_URL = Regex(
        """^https://api\.frankfurter\.dev(?::443)?/v2/rates\?base=[A-Z]{3}&quotes=[A-Z]{3}(?:,[A-Z]{3})*(?:&date=\d{4}-\d{2}-\d{2})?$""",
    )

    /** True only for an HTTPS read-only v2 rate query with no fragment, credentials, or extra parameters. */
    public fun isAllowedUrl(url: String): Boolean = ALLOWED_URL.matches(url)

    /**
     * The latest published rates for [quotes].
     *
     * One request carries every pair: the provider's quote filter is a list, and the
     * alternative — a request per currency — would put a trip's whole set on the wire
     * one at a time for no benefit.
     */
    public fun url(base: CurrencyCode, quotes: List<CurrencyCode>, day: LocalDay? = null): String? {
        val wanted = quotes.filter { it != base }.distinct().joinToString(",") { it.code }.ifEmpty { return null }
        val dated = if (day == null) "" else "&date=${day.iso}"
        return "$HOST$VERSION/rates?base=${base.code}&quotes=$wanted$dated"
    }

    /** The rates as published on [day] — used to fill a gap when the cache is empty. */
    public fun urlForDay(base: CurrencyCode, quotes: List<CurrencyCode>, day: LocalDay): String? =
        url(base, quotes, day)

    /**
     * The rows a response implies, or null if it cannot be read.
     *
     * Every row is stored as base → quote on the response's own date, so a cached rate
     * remembers the day it was true instead of pretending to be timeless. A row that
     * would be the base quoted against itself is dropped: `FxTable` treats that pair as
     * identity, and a stored `1.0` would be a claim about the provider.
     */
    public fun parse(body: String?, base: CurrencyCode): ParsedRates? {
        if (body.isNullOrBlank()) return null
        val trimmed = body.trim()
        if (!trimmed.startsWith("[")) return null
        val rates = buildList {
            var index = 0
            while (index < trimmed.length) {
                val open = trimmed.indexOf('{', index)
                if (open < 0) break
                val close = trimmed.indexOf('}', open + 1)
                if (close < 0) return null
                val row = trimmed.substring(open + 1, close)
                index = close + 1
                val quote = CurrencyCode.parseOrNull(stringField(row, "quote")) ?: continue
                val rowBase = CurrencyCode.parseOrNull(stringField(row, "base")) ?: continue
                val day = LocalDay.parseOrNull(stringField(row, "date")) ?: return null
                val raw = numberField(row, "rate") ?: continue
                val scaled = FxTable.rateFromDecimal(raw)?.takeIf { it > 0L } ?: continue
                if (rowBase != base || quote == base) continue
                add(Rate(base = rowBase, quote = quote, date = day, rateScaled = scaled))
            }
        }
        if (rates.isEmpty()) return null
        // Rows may come back from different publication dates when one central bank is a
        // day behind; the class-level `day` is the newest, and each row keeps its own.
        val newest = rates.maxByOrNull { LocalDay.toEpochDay(it.date) }?.date ?: return null
        return ParsedRates(newest, rates)
    }

    private fun stringField(row: String, name: String): String? {
        val key = "\"$name\""
        val at = row.indexOf(key)
        if (at < 0) return null
        val colon = row.indexOf(':', at + key.length)
        if (colon < 0) return null
        // Quotes are not legal inside a JSON string, so the first quoted run after the
        // key is the value — and requiring the colon first means a colon inside a value
        // can never be mistaken for the separator.
        val open = row.indexOf('"', colon + 1)
        if (open < 0) return null
        val close = row.indexOf('"', open + 1)
        if (close < 0) return null
        return row.substring(open + 1, close)
    }

    /**
     * A number as written, without its sign.
     *
     * The provider sends JSON numbers; this reads the run of digits and dots that
     * follows the colon. Anything else — a quoted string, `null`, an exponent — yields
     * null, because a rate this app cannot read exactly is not one it should store.
     */
    private fun numberField(row: String, name: String): String? {
        val key = "\"$name\""
        val at = row.indexOf(key)
        if (at < 0) return null
        val colon = row.indexOf(':', at + key.length)
        if (colon < 0) return null
        var start = colon + 1
        while (start < row.length && row[start] == ' ') start++
        var end = start
        while (end < row.length && (row[end] in '0'..'9' || row[end] == '.')) end++
        if (end == start) return null
        return row.substring(start, end)
    }
}

/** A parsed response: the newest day it mentions, and one row per quote. */
public data class ParsedRates(
    public val day: LocalDay,
    public val rates: List<Rate>,
    /**
     * Quotes the request named that the response did not price.
     *
     * Not an error — a provider is entitled to have no rate for a currency — but it is
     * the difference between "updated" and "updated, except these", and the person who
     * pressed the button deserves the second sentence.
     */
    public val missing: List<CurrencyCode> = emptyList(),
)

/**
 * Decides when a rate is old enough to be worth asking for again.
 *
 * Kept separate from the transport and from the store so the rule is one sentence
 * a test can hold: a rate is fresh while it is from today or yesterday, and stale
 * afterwards. A stale rate is still *used* — the last known figure beats no figure
 * — it is only re-fetched, and the UI prints its date so nobody mistakes it for
 * today's.
 */
public object RatePolicy {

    public const val MAX_AGE_DAYS: Int = 2

    public fun isStale(rateDay: LocalDay?, today: LocalDay): Boolean {
        if (rateDay == null) return true
        val age = LocalDay.toEpochDay(today) - LocalDay.toEpochDay(rateDay)
        return age >= MAX_AGE_DAYS || age < 0
    }

    /**
     * True when it is worth spending a request on [quotes].
     *
     * One request covers every currency the trip has used, so the cost is the same
     * whether one foreign currency is in play or six.
     */
    public fun shouldFetch(cached: Map<CurrencyCode, LocalDay?>, quotes: List<CurrencyCode>, today: LocalDay): Boolean =
        quotes.distinct().any { isStale(cached[it], today) }
}
