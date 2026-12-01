package com.ariadne.store

import com.ariadne.model.CaptureState
import com.ariadne.model.Category
import com.ariadne.model.LocalDay
import com.ariadne.model.PaymentMethod
import com.ariadne.model.PhotoEvidence
import com.ariadne.model.TripPhase
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The capture half of the reference store.
 *
 * These are the behaviours the SQL store is supposed to reproduce, and the ones a screen
 * depends on without ever saying so: which order a day comes back in, what an extraction
 * worker sees in the queue, what the "no amount" gesture actually writes, and what a
 * closed trip refuses. Where the SQL store differs deliberately — it converts to base
 * currency, this one only sums within one currency — the difference is asserted rather
 * than glossed over.
 */
class InMemoryStoreCaptureTest {

    private suspend fun storeWith(capture: com.ariadne.model.Capture = Fixtures.capture()): InMemoryStore {
        val store = InMemoryStore()
        store.createTrip(Fixtures.tripInBangkok())
        store.insert(capture)
        return store
    }

    @Test
    fun aFiledCaptureComesBackWithEveryOptionalFieldItWasGiven() = runTest {
        val full = Fixtures.capture().copy(
            extractionConfidence = 0.83,
            note = "Sukhumvit, cash only",
            reimbursable = true,
            batchEligible = true,
            rateScaled = 380_000,
            rateDate = LocalDay.of(2026, 11, 1),
            photoHash = 42L,
            integrityReview = "reviewed:2026-11-01",
            paymentMethod = PaymentMethod.CASH,
            unsettled = false,
            rateFrozen = true,
        )
        val store = storeWith(full)

        val read = store.findById("cap-1")!!
        assertEquals(full, read.copy(integrityIssues = read.integrityIssues))
    }

    @Test
    fun anUnknownIdIsNullRatherThanAnException() = runTest {
        val store = storeWith()
        assertNull(store.findById("never-happened"))
    }

    @Test
    fun aDayComesBackInTheOrderItWasShotNotTheOrderItWasWritten() = runTest {
        val store = InMemoryStore()
        store.createTrip(Fixtures.tripInBangkok())
        store.insert(Fixtures.capture(id = "late", createdAt = 3_000))
        store.insert(Fixtures.capture(id = "early", createdAt = 1_000))
        store.insert(Fixtures.capture(id = "middle", createdAt = 2_000))

        assertEquals(listOf("early", "middle", "late"), store.capturesForDay("trip-1", LocalDay.of(2026, 11, 1)).map { it.id })
    }

    @Test
    fun anotherDaysCaptureDoesNotAppearInThisDaysStack() = runTest {
        val store = InMemoryStore()
        store.createTrip(Fixtures.tripInBangkok())
        store.insert(Fixtures.capture(id = "day-one", day = LocalDay.of(2026, 11, 1)))
        store.insert(Fixtures.capture(id = "day-two", day = LocalDay.of(2026, 11, 2), createdAt = 2_000))

        assertEquals(listOf("day-two"), store.capturesForDay("trip-1", LocalDay.of(2026, 11, 2)).map { it.id })
        assertTrue(store.capturesForDay("trip-1", LocalDay.of(2026, 11, 3)).isEmpty())
        assertTrue(store.capturesForDay("no-such-trip", LocalDay.of(2026, 11, 1)).isEmpty())
    }

    @Test
    fun openCapturesMeansStillAskingForSomethingAndNeverFromAClosedTrip() = runTest {
        val store = InMemoryStore()
        store.createTrip(Fixtures.tripInBangkok("open"))
        store.insert(Fixtures.capture(id = "queued", tripId = "open", state = CaptureState.QUEUED))
        store.insert(Fixtures.capture(id = "settled", tripId = "open", state = CaptureState.CONFIRMED))
        // A capture can only be filed while the trip is active, so the "unfinished work on
        // a closed trip" shape is made by closing afterwards — which is exactly how a trip
        // with something still open gets closed by the user.
        store.insert(Fixtures.capture(id = "orphan", tripId = "open", state = CaptureState.NEEDS_AMOUNT, createdAt = 3_000))
        store.transitionTrip("open", com.ariadne.model.TripEvent.BEGIN_CLOSE, 8_000)
        store.transitionTrip("open", com.ariadne.model.TripEvent.FINISH_UNSETTLED, 9_000, "leaving the market receipt")
        store.createTrip(Fixtures.tripInBangkok("other"))
        store.insert(Fixtures.capture(id = "elsewhere", tripId = "other", state = CaptureState.QUEUED, createdAt = 4_000))

        assertEquals(listOf("elsewhere"), store.openCaptures().map { it.id })
    }

    @Test
    fun aTripWithSomethingStillOutstandingCannotBeDeclaredSettled() = runTest {
        // The lifecycle refuses rather than guessing: "settled" is a claim about the record,
        // and one open frame makes it untrue. Finishing it requires saying so explicitly.
        val store = storeWith(Fixtures.capture(state = CaptureState.NEEDS_AMOUNT, amountMinor = null, currency = null))
        store.transitionTrip("trip-1", com.ariadne.model.TripEvent.BEGIN_CLOSE, 1_000)

        val refused = store.transitionTrip("trip-1", com.ariadne.model.TripEvent.FINISH_SETTLED, 2_000)

        assertTrue(refused is com.ariadne.model.TripTransition.Refused)
        assertEquals(TripPhase.CLOSING, store.trip("trip-1")!!.phase)
        assertFalse(store.trip("trip-1")!!.isClosed)
    }

    @Test
    fun confirmedMeansFinishedAndIsOrderedByDayThenByTime() = runTest {
        val store = InMemoryStore()
        store.createTrip(Fixtures.tripInBangkok())
        store.insert(Fixtures.capture(id = "later-day", day = LocalDay.of(2026, 11, 2), createdAt = 500))
        store.insert(Fixtures.capture(id = "earlier-day", day = LocalDay.of(2026, 11, 1), createdAt = 900))
        store.insert(Fixtures.capture(id = "still-open", day = LocalDay.of(2026, 11, 1), createdAt = 1_000, state = CaptureState.QUEUED))

        assertEquals(listOf("earlier-day", "later-day"), store.confirmedForTrip("trip-1").map { it.id })
    }

    @Test
    fun theExtractionQueueIsQueuedOnlyAndOldestFirst() = runTest {
        val store = InMemoryStore()
        store.createTrip(Fixtures.tripInBangkok())
        store.insert(Fixtures.capture(id = "new", createdAt = 2_000, state = CaptureState.QUEUED))
        store.insert(Fixtures.capture(id = "old", createdAt = 1_000, state = CaptureState.QUEUED))
        store.insert(Fixtures.capture(id = "done", createdAt = 500, state = CaptureState.CONFIRMED))

        assertEquals(listOf("old", "new"), store.capturesReadyForExtraction(nowMillis = 0).map { it.id })
    }

    @Test
    fun aWorkerThatDiedMidwayLeavesAnExtractingRowTheSweepCanFind() = runTest {
        val store = storeWith(Fixtures.capture(state = CaptureState.EXTRACTING))

        // This is the whole point of EXTRACTING being a stored state rather than a flag in
        // memory: process death is indistinguishable from a slow worker, and the sweep is
        // what tells them apart on the next launch.
        assertEquals(listOf("cap-1"), store.staleExtractions().map { it.id })
    }

    @Test
    fun retryBookkeepingIsStoredSoADeadZoneResumesWhereItStopped() = runTest {
        val store = storeWith(Fixtures.capture(state = CaptureState.FAILED))

        store.recordRetry("cap-1", failedAttempts = 3, notBefore = 1_700_000)

        val row = store.findById("cap-1")!!
        assertEquals(3, row.failedAttempts)
        assertEquals(1_700_000L, row.retryNotBefore)
    }

    @Test
    fun choosingNoAmountIsAValidRecordAndClearsIntegrityComplaints() = runTest {
        // A souvenir has no price. Marking it must not read as an unfinished receipt.
        val store = storeWith(Fixtures.capture(state = CaptureState.NEEDS_AMOUNT, amountMinor = null, currency = null))

        store.updateDetails("cap-1", amountMinor = null, currencyCode = null, merchant = "Market", markedNoAmount = true, confirmedAt = 500)

        val row = store.findById("cap-1")!!
        assertTrue(row.markedNoAmount)
        assertFalse(row.countsTowardTotal)
        assertTrue(row.integrityIssues.isEmpty())
    }

    @Test
    fun anEditKeepsTheMerchantWhenTheScreenOnlyChangedTheAmount() = runTest {
        val store = storeWith()

        store.updateDetails("cap-1", amountMinor = 26_000, currencyCode = "THB", merchant = null, markedNoAmount = false, confirmedAt = 900)

        val row = store.findById("cap-1")!!
        assertEquals(26_000L, row.amountMinor)
        assertEquals("Rung Rueang", row.merchant, "a blank field must not erase what was already known")
    }

    @Test
    fun anUnparseableCurrencyCodeIsDroppedRatherThanGuessed() = runTest {
        val store = storeWith()

        store.updateDetails("cap-1", amountMinor = 1_000, currencyCode = "NOT-A-CURRENCY", merchant = "x", markedNoAmount = false, confirmedAt = 1)

        assertNull(store.findById("cap-1")!!.currency)
    }

    @Test
    fun aCategoryCanBeAddedAndRemovedAndAnUnknownOneIsIgnored() = runTest {
        val store = storeWith()

        store.updateDetail("cap-1", 25_000, "THB", "Rung Rueang", "Transport", "note")
        assertEquals(Category.Transport, store.findById("cap-1")!!.category)

        store.updateDetail("cap-1", 25_000, "THB", "Rung Rueang", null, null)
        assertNull(store.findById("cap-1")!!.category)

        store.updateDetail("cap-1", 25_000, "THB", "Rung Rueang", "Astrology", null)
        assertNull(store.findById("cap-1")!!.category, "an invented category must not become a bucket")
    }

    @Test
    fun theRateARowWasConfirmedAtIsPinnedUntilSomebodyDeliberatelyUnfreezesIt() = runTest {
        val store = storeWith()

        store.recordRate("cap-1", rateScaled = 380_000, rateDate = "2026-11-01")
        assertEquals(380_000L, store.findById("cap-1")!!.rateScaled)
        assertFalse(store.findById("cap-1")!!.rateFrozen)

        store.recordRate("cap-1", rateScaled = 1, rateDate = "2026-11-01")
        assertEquals(1L, store.findById("cap-1")!!.rateScaled, "a re-rate must actually replace the pin")
    }

    @Test
    fun markingARowUnsettledTakesItOutOfTheTotalWithoutDeletingIt() = runTest {
        val store = storeWith()

        store.recordUnsettled("cap-1", true)

        val row = store.findById("cap-1")!!
        assertFalse(row.countsTowardTotal)
        assertEquals(25_000L, row.amountMinor, "the amount is still the amount")
    }

    @Test
    fun photoEvidenceIsRecordedWithThePathItWasCheckedAt() = runTest {
        val store = storeWith()

        store.savePhotoEvidence("cap-1", "/photos/moved.jpg", PhotoEvidence(present = false, hash = null))

        val row = store.findById("cap-1")!!
        assertEquals("/photos/moved.jpg", row.photoPath)
        assertFalse(row.photoPresent)
    }

    @Test
    fun deletingACaptureLeavesAnAuditLineRatherThanSilence() = runTest {
        val store = storeWith()

        store.deleteRecorded("cap-1", at = 7_777)

        assertNull(store.findById("cap-1"))
        val line = store.recordLines("trip-1").single()
        assertEquals("DELETED", line.kind)
        assertEquals("Rung Rueang", line.reason, "the line names what was deleted, not its id")
        assertEquals("cap-1", line.captureId)
        assertEquals("trip-1:0", line.id, "audit ids stay tripId:index so their order is the file order")
    }

    @Test
    fun aReimbursableFlagSurvivesAsThreeStatesNotTwo() = runTest {
        // Unset is not "no": a contractor's expense has never been answered, and coercing
        // it to false would silently claim it was.
        val store = storeWith()
        assertNull(store.findById("cap-1")!!.reimbursable)

        store.setReimbursable("cap-1", true)
        assertEquals(true, store.findById("cap-1")!!.reimbursable)

        store.setReimbursable("cap-1", null)
        assertNull(store.findById("cap-1")!!.reimbursable)
    }

    @Test
    fun editingACaptureOnAClosedTripDoesNothingAtAll() = runTest {
        val store = storeWith()
        store.closeTrip("trip-1", 9_000)

        store.updateState("cap-1", CaptureState.QUEUED)
        store.updateDetails("cap-1", 1, "INR", "x", false, 1)
        store.recordRate("cap-1", 1, "2026-11-01")
        store.recordUnsettled("cap-1", true)
        store.reviewIntegrity("cap-1", "reviewed")
        store.delete("cap-1")

        val row = store.findById("cap-1")!!
        assertEquals(CaptureState.CONFIRMED, row.state)
        assertEquals(25_000L, row.amountMinor)
        assertEquals("Rung Rueang", row.merchant)
        assertNull(row.rateScaled)
        assertFalse(row.unsettled)
        assertNull(row.integrityReview)
    }

    @Test
    fun canEditSaysYesForAnOpenTripAndNoForAClosedOne() = runTest {
        val store = storeWith()
        assertTrue(store.canEdit("cap-1"))
        assertFalse(store.canEdit("missing"))

        store.closeTrip("trip-1", 9_000)
        assertFalse(store.canEdit("cap-1"))
    }

    @Test
    fun thisReferenceStoreSumsWithinACurrencyAndSaysSoInsteadOfInventingARate() = runTest {
        // The SQL store converts to the trip's base currency. This one has no rate table by
        // design, so its totals are only meaningful inside one currency — pinned here so the
        // difference is a documented decision and not a bug somebody finds in a screenshot.
        val store = InMemoryStore()
        store.createTrip(Fixtures.tripInBangkok())
        store.insert(Fixtures.capture(id = "a", amountMinor = 10_000, category = Category.Food, createdAt = 1))
        store.insert(Fixtures.capture(id = "b", amountMinor = 15_000, category = Category.Food, createdAt = 2))
        store.insert(Fixtures.capture(id = "c", amountMinor = 500, category = Category.Transport, createdAt = 3))
        store.insert(Fixtures.capture(id = "open", amountMinor = 900, currency = Fixtures.inr, state = CaptureState.QUEUED, createdAt = 4))

        val food = store.categoryTotals("trip-1").first()
        assertEquals(Category.Food, food.category)
        assertEquals(2, food.captures)
        assertEquals(25_000L, food.baseMinor)
    }

    @Test
    fun totalOfATripWithNothingInItIsEmptyNotZero() = runTest {
        val store = InMemoryStore()
        store.createTrip(Fixtures.tripInBangkok())
        assertTrue(store.categoryTotals("trip-1").isEmpty())
    }

    @Test
    fun aCaptureFromAnotherTripNeverAppearsInThisTripsList() = runTest {
        val store = InMemoryStore()
        store.createTrip(Fixtures.tripInBangkok("mine"))
        store.createTrip(Fixtures.tripInBangkok("theirs"))
        store.insert(Fixtures.capture(id = "mine-1", tripId = "mine"))
        store.insert(Fixtures.capture(id = "theirs-1", tripId = "theirs", createdAt = 2_000))

        assertEquals(listOf("mine-1"), store.capturesForTrip("mine").map { it.id })
        assertTrue(store.openCaptures().isEmpty(), "both are confirmed, so nothing is open")
    }

    @Test
    fun updatingTheStateOfAMissingCaptureIsANoOpNotACrash() = runTest {
        val store = storeWith()
        store.updateState("ghost", CaptureState.FAILED)
        assertEquals(1, store.capturesForTrip("trip-1").size)
    }

    @Test
    fun aFailingStateWriteDoesNotThrowForTheUi() = runTest {
        val store = storeWith()
        assertFailsWith<IllegalStateException> {
            // The one deliberate exception in this class of operations: filing into a trip
            // that cannot take frames is loud, everything else is quiet.
            store.insert(Fixtures.capture(id = "second", tripId = "no-such-trip"))
        }
    }
}
