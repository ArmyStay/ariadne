package com.ariadne.store

import com.ariadne.model.Capture
import com.ariadne.model.CaptureState
import com.ariadne.model.Category
import com.ariadne.model.CurrencyCode
import com.ariadne.model.LocalDay
import com.ariadne.model.PaymentMethod
import com.ariadne.model.Rate
import com.ariadne.model.Traveller
import com.ariadne.model.TravellerEntry
import com.ariadne.model.Trip
import com.ariadne.model.TripPhase

/**
 * The shapes the tests write over and over, in one place so a change to a field breaks
 * one file instead of thirty.
 *
 * Everything here is named after the situation it stands for rather than its contents —
 * [tripInBangkok], [cashCapture] — because a test failure should read as a sentence.
 */
internal object Fixtures {
    val inr: CurrencyCode = CurrencyCode.of("INR")
    val thb: CurrencyCode = CurrencyCode.of("THB")

    fun tripInBangkok(id: String = "trip-1", phase: TripPhase = TripPhase.ACTIVE): Trip = Trip(
        id = id,
        name = "Bangkok",
        startDate = LocalDay.of(2026, 11, 1),
        endDate = LocalDay.of(2026, 11, 3),
        baseCurrency = inr,
        homeCurrency = inr,
        phase = phase,
        closedAt = if (phase == TripPhase.CLOSED) 9000L else null,
    )

    fun capture(
        id: String = "cap-1",
        tripId: String = "trip-1",
        day: LocalDay = LocalDay.of(2026, 11, 1),
        createdAt: Long = 1_000,
        state: CaptureState = CaptureState.CONFIRMED,
        amountMinor: Long? = 25_000,
        currency: CurrencyCode? = thb,
        merchant: String? = "Rung Rueang",
        category: Category? = Category.Food,
    ): Capture = Capture(
        id = id,
        tripId = tripId,
        localDate = day,
        photoPath = "/photos/$id.jpg",
        createdAt = createdAt,
        state = state,
        amountMinor = amountMinor,
        currency = currency,
        merchant = merchant,
        category = category,
        confirmedAt = if (state.isFinished) createdAt else null,
        photoPresent = true,
    )

    fun cashCapture(id: String = "cap-cash", tripId: String = "trip-1"): Capture =
        capture(id = id, tripId = tripId).copy(paymentMethod = PaymentMethod.CASH)

    fun rate(date: LocalDay = LocalDay.of(2026, 11, 1), scaled: Long = 380_000): Rate =
        Rate(base = thb, quote = inr, date = date, rateScaled = scaled)

    fun traveller(id: String = "trav-1", fingerprint: String = "fp-1", tripId: String = "trip-1"): Traveller = Traveller(
        id = id,
        tripId = tripId,
        name = "Anu",
        addedAt = 5_000,
        codeFingerprint = fingerprint,
        entries = listOf(
            TravellerEntry(LocalDay.of(2026, 11, 1), 12_000, thb, Category.Food, "RR", 11),
            TravellerEntry(LocalDay.of(2026, 11, 2), 800, inr, null, null, 12),
        ),
    )
}
