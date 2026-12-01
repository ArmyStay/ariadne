package com.ariadne.store

import com.ariadne.model.CaptureState
import com.ariadne.model.LocalDay
import com.ariadne.model.PaymentMethod
import com.ariadne.model.Settings
import com.ariadne.model.TripPhase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Days, rates, travellers, settings, the archive snapshot, and the change signal.
 *
 * The archive path is the one where a mistake is unrecoverable — it clears the device and
 * writes somebody's whole record back — so it gets the most attention here: what survives
 * a round trip, what is deliberately not trusted from the file, and what happens to a
 * snapshot that mentions a trip it carries no captures for.
 */
class InMemoryStoreDaysAndRatesTest {

    @Test
    fun closingADayRecordsWhenAndReopeningForgetsIt() = runTest {
        val store = InMemoryStore()
        store.createTrip(Fixtures.tripInBangkok())

        store.closeDay("trip-1", LocalDay.of(2026, 11, 2), 4_242)
        val closed = store.dayCards("trip-1").single { it.localDate == LocalDay.of(2026, 11, 2) }
        assertEquals(4_242L, closed.closedAt)

        store.reopenDay("trip-1", LocalDay.of(2026, 11, 2))
        assertNull(store.dayCards("trip-1").single { it.localDate == LocalDay.of(2026, 11, 2) }.closedAt)
    }

    @Test
    fun dayCardsComeBackInCalendarOrder() = runTest {
        val store = InMemoryStore()
        store.createTrip(Fixtures.tripInBangkok())
        assertEquals(
            listOf("2026-11-01", "2026-11-02", "2026-11-03"),
            store.dayCards("trip-1").map { it.localDate.iso },
        )
    }

    @Test
    fun closingADayOnAClosedTripDoesNothingAndADayOutsideTheTripIsIgnored() = runTest {
        val store = InMemoryStore()
        store.createTrip(Fixtures.tripInBangkok())
        store.closeDay("trip-1", LocalDay.of(2027, 1, 1), 1)
        assertNull(store.dayCards("trip-1").single { it.localDate == LocalDay.of(2026, 11, 1) }.closedAt)
        assertEquals(3, store.dayCards("trip-1").size, "a day outside the trip must not be invented")

        store.closeTrip("trip-1", 9_000)
        store.closeDay("trip-1", LocalDay.of(2026, 11, 1), 10_000)
        assertNull(store.dayCards("trip-1").first().closedAt)
    }

    @Test
    fun aRateIsUpsertedPerPairAndDayAndDeletingAPairLeavesTheOthers() = runTest {
        val store = InMemoryStore()
        store.upsertRate(Fixtures.rate(LocalDay.of(2026, 11, 1), 380_000))
        store.upsertRate(Fixtures.rate(LocalDay.of(2026, 11, 2), 381_000))
        store.upsertRate(Fixtures.rate(LocalDay.of(2026, 11, 1), 380_500))
        store.upsertRate(com.ariadne.model.Rate(Fixtures.inr, Fixtures.thb, LocalDay.of(2026, 11, 1), 26_300))

        assertEquals(3, store.allRates().size, "same pair and day replaces; a new pair is a new row")
        assertEquals(380_500L, store.allRates().single { it.base == Fixtures.thb && it.date == LocalDay.of(2026, 11, 1) }.rateScaled)

        store.deleteRate(Fixtures.thb, Fixtures.inr)

        assertEquals(listOf("INR"), store.allRates().map { it.base.code }, "a wrong rate has to be removable, and only that pair")
    }

    @Test
    fun aTravellerComesBackWithEveryLineTheySent() = runTest {
        val store = InMemoryStore()
        store.createTrip(Fixtures.tripInBangkok())

        store.addTraveller(Fixtures.traveller())

        val read = store.travellers("trip-1").single()
        assertEquals("Anu", read.name)
        assertEquals(2, read.entries.size)
        assertEquals(read, store.travellerByCode("trip-1", "fp-1"))
        assertNull(store.travellerByCode("trip-1", "some-other-code"))
        assertNull(store.travellerByCode("another-trip", "fp-1"), "a code only means something inside its trip")
    }

    @Test
    fun travellersComeBackInTheOrderTheyWereAddedAndARemovedOneIsGone() = runTest {
        val store = InMemoryStore()
        store.createTrip(Fixtures.tripInBangkok())
        store.addTraveller(Fixtures.traveller("later", "fp-b").copy(addedAt = 900))
        store.addTraveller(Fixtures.traveller("earlier", "fp-a").copy(addedAt = 100))

        assertEquals(listOf("earlier", "later"), store.travellers("trip-1").map { it.id })

        store.removeTraveller("earlier")
        assertEquals(listOf("later"), store.travellers("trip-1").map { it.id })
        Unit
    }

    @Test
    fun aClosedTripTakesNoTravellersAndLosesNone() = runTest {
        val store = InMemoryStore()
        store.createTrip(Fixtures.tripInBangkok())
        store.addTraveller(Fixtures.traveller())
        store.closeTrip("trip-1", 9_000)

        store.addTraveller(Fixtures.traveller("late", "fp-2"))
        store.removeTraveller("trav-1")

        assertEquals(listOf("trav-1"), store.travellers("trip-1").map { it.id })
    }

    @Test
    fun settingsRoundTripIncludingTheOnesNobodySetsTwice() = runTest {
        val store = InMemoryStore()
        assertEquals("", store.settings().appLanguage, "no saved choice is not a guess at one")

        val saved = Settings(
            appLanguage = "ta",
            preferencesConfirmed = true,
            introCompleted = true,
            displayName = "Priya",
            theme = Settings.Theme.DARK,
            reminder = com.ariadne.model.Reminder(enabled = true, hour = 20, minute = 30),
            reminderAsked = true,
        )
        store.saveSettings(saved)

        assertEquals(saved, store.settings())
    }

    @Test
    fun anArchiveRestoreReplacesEverythingRatherThanMerging() = runTest {
        val store = InMemoryStore()
        store.createTrip(Fixtures.tripInBangkok("stale"))
        store.insert(Fixtures.capture(id = "stale-cap", tripId = "stale"))

        store.replaceWithSnapshot(
            StoreSnapshot(
                settings = Settings(appLanguage = "en"),
                trips = listOf(Fixtures.tripInBangkok("restored")),
                captures = listOf(Fixtures.capture(id = "restored-cap", tripId = "restored")),
                rates = listOf(Fixtures.rate()),
                travellers = listOf(Fixtures.traveller(tripId = "restored")),
            ),
        )

        assertEquals(listOf("restored"), store.trips().map { it.id })
        assertTrue(store.capturesForTrip("stale").isEmpty(), "the old trip's captures must not survive the restore")
        assertEquals(listOf("restored-cap"), store.capturesForTrip("restored").map { it.id })
        assertEquals(1, store.allRates().size)
        assertEquals(3, store.dayCards("restored").size, "day cards are rebuilt from the trip's dates")
    }

    @Test
    fun aSnapshotThatMentionsACaptureFromNoTripNeverReachesTheStore() = runTest {
        // An archive is a file somebody can edit. A capture whose trip is not in the same
        // snapshot would be an orphan row: visible to nothing, undeletable, and counted as
        // storage. The reference store drops it; the SQL store's foreign key now does.
        val store = InMemoryStore()

        store.replaceWithSnapshot(
            StoreSnapshot(
                trips = listOf(Fixtures.tripInBangkok("kept")),
                captures = listOf(
                    Fixtures.capture(id = "kept-cap", tripId = "kept"),
                    Fixtures.capture(id = "orphan", tripId = "absent", createdAt = 2_000),
                ),
                travellers = listOf(Fixtures.traveller(tripId = "absent")),
                recordLines = listOf(com.ariadne.model.RecordLine("absent:0", "absent", 1, "DELETED", "x", null)),
            ),
        )

        assertEquals(listOf("kept-cap"), store.allCaptures().map { it.id })
        assertTrue(store.travellers("absent").isEmpty())
        assertTrue(store.recordLines("absent").isEmpty())
    }

    @Test
    fun aRestoredDayKeepsTheClosedTimestampItWasArchivedWith() = runTest {
        val store = InMemoryStore()
        val day = LocalDay.of(2026, 11, 2)

        store.replaceWithSnapshot(
            StoreSnapshot(
                trips = listOf(Fixtures.tripInBangkok()),
                days = listOf(com.ariadne.model.DayCard("whatever-id", "trip-1", day, closedAt = 5_555)),
            ),
        )

        val restored = store.dayCards("trip-1").single { it.localDate == day }
        assertEquals(5_555L, restored.closedAt)
        assertEquals("trip-1:2026-11-02", restored.id, "day ids are derived, so an archive cannot smuggle its own")
    }

    @Test
    fun theChangeSignalMovesOnEveryWriteAndNotOnReads() = runTest {
        // One signal for "something changed", bumped per write, is how the screens know to
        // re-read without polling. A read that bumped it would make every redraw a write.
        val store = InMemoryStore()
        val before = store.changes.first()

        store.trips()
        store.allRates()
        store.settings()
        assertEquals(before, store.changes.first(), "reads must not bump")

        store.createTrip(Fixtures.tripInBangkok())
        assertTrue(store.changes.first() > before)
        assertEquals(store.changes.first(), store.changeFlow().first())
    }

    @Test
    fun aCaptureFiledIntoAClosingTripIsRefusedBecauseClosingIsAWarningNotASwitch() = runTest {
        // CLOSING is the window where the person is looking at what is left. Filing more is
        // exactly what the window exists to prevent, and acceptsCaptures says so.
        val store = InMemoryStore()
        store.createTrip(Fixtures.tripInBangkok())
        store.transitionTrip("trip-1", com.ariadne.model.TripEvent.BEGIN_CLOSE, 1_000)

        val failed = runCatching { store.insert(Fixtures.capture()) }.exceptionOrNull()

        assertTrue(failed is IllegalStateException)
        assertTrue(store.capturesForTrip("trip-1").isEmpty())
    }

    @Test
    fun aCaptureInAClosingTripCanStillBeEditedUntilTheTripActuallyCloses() = runTest {
        // The distinction that matters: closing stops new frames, it does not freeze the
        // ones already filed — somebody is reviewing them, that is the whole point.
        val store = InMemoryStore()
        store.createTrip(Fixtures.tripInBangkok())
        store.insert(Fixtures.capture())
        store.transitionTrip("trip-1", com.ariadne.model.TripEvent.BEGIN_CLOSE, 1_000)

        store.updateState("cap-1", CaptureState.NEEDS_CONFIRMATION)

        assertEquals(CaptureState.NEEDS_CONFIRMATION, store.findById("cap-1")!!.state)
        assertEquals(TripPhase.CLOSING, store.trip("trip-1")!!.phase)
    }

    @Test
    fun settingThePaymentMethodWritesItToTheTripAndToTheOneCaptureNominated() = runTest {
        val store = InMemoryStore()
        store.createTrip(Fixtures.tripInBangkok())
        store.insert(Fixtures.capture(id = "cap-1"))
        store.insert(Fixtures.capture(id = "cap-2", createdAt = 2_000))

        store.setPayment("trip-1", "cap-2", PaymentMethod.CARD)

        assertEquals(PaymentMethod.CARD, store.trip("trip-1")!!.lastPaymentMethod)
        assertEquals(PaymentMethod.CARD, store.findById("cap-2")!!.paymentMethod)
        assertNull(store.findById("cap-1")!!.paymentMethod, "the choice does not smear across the trip")
    }

    @Test
    fun settingThePaymentMethodForACaptureFromAnotherTripLeavesItAlone() = runTest {
        val store = InMemoryStore()
        store.createTrip(Fixtures.tripInBangkok("mine"))
        store.createTrip(Fixtures.tripInBangkok("theirs"))
        store.insert(Fixtures.capture(id = "their-cap", tripId = "theirs"))

        store.setPayment("mine", "their-cap", PaymentMethod.CASH)

        assertEquals(PaymentMethod.CASH, store.trip("mine")!!.lastPaymentMethod)
        assertNull(store.findById("their-cap")!!.paymentMethod)
    }

    @Test
    fun aClosedTripIgnoresAPaymentMethodChange() = runTest {
        val store = InMemoryStore()
        store.createTrip(Fixtures.tripInBangkok())
        store.closeTrip("trip-1", 9_000)

        store.setPayment("trip-1", null, PaymentMethod.CARD)

        assertNull(store.trip("trip-1")!!.lastPaymentMethod)
        assertFalse(store.trip("trip-1")!!.acceptsCaptures)
    }
}
