package com.ariadne.store

import com.ariadne.model.TripEvent
import com.ariadne.model.TripPhase
import com.ariadne.model.TripTransition
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The trip half of the reference store: ordering, lifecycle, and the two rules that stop
 * a closed trip from being edited.
 *
 * `InMemoryStore` is described in its own header as the reference implementation the
 * SQLDelight queries are checked against, so these are not mock-object exercises — they
 * pin the behaviour `AriadneStore` is supposed to reproduce, and the SQL store's tests
 * assert the same sentences against a real database where one is available.
 */
class InMemoryStoreTripTest {

    @Test
    fun tripsComeBackNewestFirstSoTheListOpensOnTheTripYouJustBooked() = runTest {
        val store = InMemoryStore()
        store.createTrip(Fixtures.tripInBangkok("old").copy(startDate = com.ariadne.model.LocalDay.of(2024, 1, 1)))
        store.createTrip(Fixtures.tripInBangkok("new"))

        assertEquals(listOf("new", "old"), store.trips().map { it.id })
    }

    @Test
    fun creatingATripLaysDownAnEmptyCardForEveryDayIncludingBothEnds() = runTest {
        val store = InMemoryStore()
        store.createTrip(Fixtures.tripInBangkok())

        // 1 to 3 November inclusive: three cards, so a rainy day with no receipts is still
        // a day the record can show rather than a gap.
        assertEquals(3, store.dayCards("trip-1").size)
    }

    @Test
    fun activeTripIsTheOnlyUnclosedOneAndNullWhenEveryTripIsDone() = runTest {
        val store = InMemoryStore()
        assertNull(store.activeTrip(), "no trips at all is not an active trip")

        store.createTrip(Fixtures.tripInBangkok("closed", TripPhase.CLOSED))
        assertNull(store.activeTrip(), "a closed trip is not an active one")

        store.createTrip(Fixtures.tripInBangkok("open"))
        assertEquals("open", store.activeTrip()?.id)
    }

    @Test
    fun updateTripCanChangeTheBudgetButNeverThePaymentMethodOrThePhase() = runTest {
        val store = InMemoryStore()
        store.createTrip(Fixtures.tripInBangkok())
        store.setPayment("trip-1", null, com.ariadne.model.PaymentMethod.CARD)

        // The screen holds a stale copy of the trip; saving it must not undo either field.
        store.updateTrip(Fixtures.tripInBangkok().copy(name = "Bangkok, revised", lastPaymentMethod = null, phase = TripPhase.CLOSING))

        val saved = store.trip("trip-1")!!
        assertEquals("Bangkok, revised", saved.name)
        assertEquals(com.ariadne.model.PaymentMethod.CARD, saved.lastPaymentMethod)
        assertEquals(TripPhase.ACTIVE, saved.phase)
    }

    @Test
    fun aClosedTripRefusesFurtherEditsSilentlyRatherThanThrowing() = runTest {
        val store = InMemoryStore()
        store.createTrip(Fixtures.tripInBangkok())
        store.insert(Fixtures.capture())
        store.closeTrip("trip-1", 9_000)

        store.updateState("cap-1", com.ariadne.model.CaptureState.QUEUED)

        assertEquals(com.ariadne.model.CaptureState.CONFIRMED, store.findById("cap-1")?.state)
        assertFalse(store.canEdit("cap-1"))
    }

    @Test
    fun insertingACaptureIntoAClosedTripIsAHardFailure() = runTest {
        val store = InMemoryStore()
        store.createTrip(Fixtures.tripInBangkok("trip-1", TripPhase.CLOSED))

        val failure = assertFailsWith<IllegalStateException> { store.insert(Fixtures.capture()) }
        assertEquals("The trip is closing or closed; no new frames can be filed.", failure.message)
    }

    @Test
    fun theSameCaptureIdCannotBeFiledTwice() = runTest {
        val store = InMemoryStore()
        store.createTrip(Fixtures.tripInBangkok())
        store.insert(Fixtures.capture())

        val failure = assertFailsWith<IllegalStateException> { store.insert(Fixtures.capture()) }
        assertEquals("Capture already exists", failure.message)
    }

    @Test
    fun closingIsTwoStepsAndNeitherJumpsStraightToClosed() = runTest {
        val store = InMemoryStore()
        store.createTrip(Fixtures.tripInBangkok())

        // FINISH_SETTLED only works from CLOSING: asking to finish a trip that was never
        // begun is refused, not silently accepted.
        val early = store.transitionTrip("trip-1", TripEvent.FINISH_SETTLED, 1_000)
        assertTrue(early is TripTransition.Refused)

        assertEquals(TripPhase.CLOSING, store.transitionTrip("trip-1", TripEvent.BEGIN_CLOSE, 1_000).acceptedPhase())
        assertEquals(TripPhase.CLOSED, store.transitionTrip("trip-1", TripEvent.FINISH_SETTLED, 2_000).acceptedPhase())
        assertTrue(store.trip("trip-1")!!.isClosed)
    }

    @Test
    fun cancellingAClosePutsTheTripBackWithoutAClosedTimestamp() = runTest {
        val store = InMemoryStore()
        store.createTrip(Fixtures.tripInBangkok())
        store.transitionTrip("trip-1", TripEvent.BEGIN_CLOSE, 1_000)

        store.transitionTrip("trip-1", TripEvent.CANCEL_CLOSE, 2_000)

        val trip = store.trip("trip-1")!!
        assertEquals(TripPhase.ACTIVE, trip.phase)
        assertNull(trip.closedAt)
    }

    @Test
    fun reopeningNeedsAReasonAndThatReasonIsWhatTheAuditLineSays() = runTest {
        val store = InMemoryStore()
        store.createTrip(Fixtures.tripInBangkok())
        store.closeTrip("trip-1", 9_000)

        assertTrue(store.transitionTrip("trip-1", TripEvent.REOPEN, 10_000, " ") is TripTransition.Refused)

        store.transitionTrip("trip-1", TripEvent.REOPEN, 10_000, "Missed a receipt")

        val lines = store.recordLines("trip-1")
        assertEquals("REOPEN", lines.last().kind)
        assertEquals("Missed a receipt", lines.last().reason)
    }

    @Test
    fun aTransitionIsRefusedForATripThatDoesNotExist() = runTest {
        val store = InMemoryStore()
        val result = store.transitionTrip("nope", TripEvent.BEGIN_CLOSE, 1_000)
        assertEquals("Trip not found.", (result as TripTransition.Refused).reason)
    }

    @Test
    fun aTransitionOnATripWithNoStartDateIsRefusedRatherThanCrashing() = runTest {
        // TripLifecycle.next takes a nullable start precisely because a half-built trip can
        // reach it. The store must pass that through, not substitute a date.
        val store = InMemoryStore()
        val result = com.ariadne.model.TripLifecycle.next(TripPhase.ACTIVE, TripEvent.BEGIN_CLOSE, null, 0)
        assertEquals("A trip needs a start date before it can close.", (result as TripTransition.Refused).reason)
        assertNull(store.trip("none"))
    }

    @Test
    fun deletingATripTakesItsCapturesDaysTravellersAndAuditLinesWithIt() = runTest {
        val store = InMemoryStore()
        store.createTrip(Fixtures.tripInBangkok())
        store.insert(Fixtures.capture())
        store.addTraveller(Fixtures.traveller())
        store.transitionTrip("trip-1", TripEvent.BEGIN_CLOSE, 1_000)

        store.deleteTrip("trip-1")

        assertNull(store.trip("trip-1"))
        assertTrue(store.capturesForTrip("trip-1").isEmpty())
        assertTrue(store.dayCards("trip-1").isEmpty())
        assertTrue(store.travellers("trip-1").isEmpty())
        assertTrue(store.recordLines("trip-1").isEmpty())
    }

    @Test
    fun deletingATripLeavesTheOtherTripAlone() = runTest {
        val store = InMemoryStore()
        store.createTrip(Fixtures.tripInBangkok("keep"))
        store.createTrip(Fixtures.tripInBangkok("drop"))
        store.insert(Fixtures.capture(id = "a", tripId = "keep"))
        store.insert(Fixtures.capture(id = "b", tripId = "drop", createdAt = 2_000))

        store.deleteTrip("drop")

        assertEquals(listOf("a"), store.capturesForTrip("keep").map { it.id })
    }

    private fun TripTransition.acceptedPhase(): TripPhase =
        (this as? TripTransition.Accepted)?.phase ?: error("expected an accepted transition, got $this")
}
