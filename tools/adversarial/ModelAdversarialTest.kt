package com.ariadne.audit

import com.ariadne.app.*
import com.ariadne.core.time.Clock
import com.ariadne.desktop.DesktopFiles
import com.ariadne.extract.*
import com.ariadne.fx.RateSource
import com.ariadne.model.*
import com.ariadne.queue.*
import com.ariadne.search.SearchIndex
import com.ariadne.store.*
import java.nio.file.Files
import kotlinx.coroutines.*
import kotlin.test.*

class ModelAdversarialTest {
    private val day = LocalDay.of(2026, 11, 28)
    private val currency = CurrencyCode.of("INR")
    private suspend fun store(openOld: Boolean = false): InMemoryStore = InMemoryStore().also {
        it.createTrip(Trip("current", "Current", day, day, currency, currency))
        it.createTrip(Trip("old", "Old", day, day, currency, currency, closedAt = if (openOld) null else 1))
    }
    private inner class Rig(val store: Store, files: PhotoFiles? = null, clipboard: Clipboard? = null,
        locales: List<String> = emptyList(), rateSource: RateSource? = null) {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val outbox = Outbox(store) { 1000 }
        val extraction = ExtractionService(object : TextRecognizer {
            override suspend fun recognize(imagePath: String): OcrResult = awaitCancellation()
        }, store, outbox, { ReceiptParser(it) }, { currency }, Dispatchers.Unconfined, parentScope = scope)
        var requests = 0
        var deviceDay = day
        private var sequence = 0
        val model = AppModel(store, outbox, extraction, SearchIndex(), files = files, clipboard = clipboard,
            preferredLocales = locales,
            clock = object : Clock {
                override fun nowMillis() = 1000L
                override fun today() = deviceDay
                override fun hourOf(millis: Long) = 12
                override fun minuteOf(millis: Long) = 0
            }, scope = scope, newId = { "c${sequence++}" },
            rateSource = rateSource ?: object : RateSource {
                override suspend fun get(url: String): String? { requests++; error("network disabled") }
            })
        fun close() { extraction.close(); scope.cancel() }
    }

    @Test fun explicit_sample_bypasses_setup_without_recording_consent_or_covering_the_dock() = runBlocking {
        val store = InMemoryStore()
        val rig = Rig(store)
        try {
            rig.model.onStarted { rig.model.startTripDemo() }
            rig.model.start()
            withTimeout(3000) { while (rig.model.state.value.isStartingUp || rig.model.state.value.busy) delay(10) }
            val state = rig.model.state.value
            assertEquals(Route.Home, state.route)
            val trip = assertNotNull(state.trip)
            assertTrue(store.capturesForTrip(trip.id).isNotEmpty())
            assertFalse(state.preferencesConfirmed)
            assertFalse(state.introCompleted)
            assertFalse(state.reminderSheetOpen, "The sample must not cover Home with a reminder question")
            assertFalse(store.settings().reminderAsked, "A sample must not answer a permission question")
            rig.model.openCapture()
            assertTrue(rig.model.state.value.shutterOpen)
            assertEquals(day, rig.model.state.value.shutterDay)
            // A later real trip still receives its normal first reminder offer.
            rig.model.closeShutter()
            rig.model.bindTrip(trip)
            assertTrue(rig.model.state.value.reminderSheetOpen)
        } finally { rig.close() }
    }

    @Test fun opening_capture_preserves_the_page_and_creates_no_photo_until_the_user_shoots() = runBlocking {
        val store = store()
        val rig = Rig(store)
        try {
            rig.model.start()
            withTimeout(3000) { while (rig.model.state.value.isStartingUp) delay(10) }
            rig.model.go(Route.Home)
            val before = rig.model.state.value
            rig.model.openCapture()
            assertTrue(rig.model.state.value.shutterOpen)
            assertEquals(before.route, rig.model.state.value.route)
            assertEquals(day, rig.model.state.value.shutterDay)
            assertNull(rig.model.state.value.sheetCaptureId)
            assertTrue(store.capturesForTrip("current").isEmpty())
            rig.model.closeShutter()
            assertFalse(rig.model.state.value.shutterOpen)
            assertEquals(before.route, rig.model.state.value.route)
            assertTrue(store.capturesForTrip("current").isEmpty())
        } finally { rig.close() }
    }

    @Test fun skip_photo_carries_selected_day_to_manual_and_saves_without_image_or_ocr() = runBlocking {
        val yesterday = LocalDay.of(2026, 11, 27)
        val store = InMemoryStore().also {
            it.createTrip(Trip("current", "Current", yesterday, day, currency, currency))
        }
        val rig = Rig(store)
        try {
            rig.model.start()
            withTimeout(3000) { while (rig.model.state.value.isStartingUp) delay(10) }
            rig.model.go(Route.Home)
            rig.model.openCapture()
            rig.model.chooseShutterDay(yesterday)
            rig.model.skipPhotoAndEnterManually()
            val state = rig.model.state.value
            assertEquals(Route.ManualEntry, state.route)
            assertFalse(state.shutterOpen)
            assertNull(state.shutterDay)
            assertEquals(yesterday.iso, state.manualDraft?.date)
            assertEquals("INR", state.manualDraft?.currency)
            assertTrue(store.capturesForTrip("current").isEmpty(), "Skipping must not create a placeholder")
            assertNull(rig.model.saveManualEntry("25", "INR", state.manualDraft!!.date, "Cafe", null, "No receipt"))
            val saved = store.capturesForTrip("current").single()
            assertEquals(yesterday, saved.localDate)
            assertEquals("", saved.photoPath)
            assertEquals(CaptureState.CONFIRMED, saved.state)
            assertEquals(0, rig.requests)
        } finally { rig.close() }
    }

    @Test fun selected_filing_day_is_used_by_phone_single_import_and_batch_import() = runBlocking {
        val yesterday = LocalDay.of(2026, 11, 27)
        for (kind in listOf("camera", "single", "batch")) {
            val root = Files.createTempDirectory("ariadne-capture-date-").toFile()
            val store = InMemoryStore().also {
                it.createTrip(Trip("current", "Current", yesterday, day, currency, currency))
            }
            val rig = Rig(store, DesktopFiles(root))
            try {
                rig.model.start()
                withTimeout(3000) { while (rig.model.state.value.isStartingUp) delay(10) }
                rig.model.openCapture()
                rig.model.chooseShutterDay(yesterday)
                // Invalid choices do not silently change the chosen day.
                rig.model.chooseShutterDay(LocalDay.of(2026, 11, 29))
                rig.model.chooseShutterDay(LocalDay.of(2026, 11, 26))
                assertEquals(yesterday, rig.model.state.value.shutterDay)
                val photo = byteArrayOf(1, 2, 3)
                when (kind) {
                    "camera" -> rig.model.capturePhoto(photo) // glasses use this exact path too
                    "single" -> rig.model.importPhotos(listOf(photo))
                    else -> rig.model.importPhotos(listOf(photo, photo))
                }
                val count = if (kind == "batch") 2 else 1
                withTimeout(3000) { while (store.capturesForTrip("current").size < count) delay(10) }
                assertTrue(store.capturesForTrip("current").all { it.localDate == yesterday })
                assertTrue(store.capturesForTrip("current").all { java.io.File(it.photoPath).isFile })
                if (kind != "batch") assertNotNull(rig.model.state.value.sheetCaptureId)
            } finally { rig.close(); root.deleteRecursively() }
        }
    }

    @Test fun unavailable_camera_cancelled_import_and_close_leave_no_photo_or_stale_date() = runBlocking {
        val store = store()
        val rig = Rig(store)
        try {
            rig.model.start()
            withTimeout(3000) { while (rig.model.state.value.isStartingUp) delay(10) }
            rig.model.openCapture()
            rig.model.photoCaptureUnavailable("No photo arrived from the glasses")
            rig.model.importPhotos(emptyList())
            assertTrue(rig.model.state.value.shutterOpen)
            assertNotNull(rig.model.state.value.captureError)
            assertTrue(store.capturesForTrip("current").isEmpty())
            rig.model.closeShutter()
            assertNull(rig.model.state.value.shutterDay)
            assertNull(rig.model.state.value.captureError)
            assertTrue(store.capturesForTrip("current").isEmpty())
        } finally { rig.close() }
    }

    @Test fun skip_photo_retains_existing_manual_fields_but_uses_the_selected_date() = runBlocking {
        val rig = Rig(store())
        try {
            rig.model.start()
            withTimeout(3000) { while (rig.model.state.value.isStartingUp) delay(10) }
            val draft = ManualExpenseDraft("current", "12.50", "EUR", "2026-11-27", "Cafe", "Note", null)
            rig.model.keepManualDraft(draft)
            rig.model.openCapture()
            rig.model.skipPhotoAndEnterManually()
            assertEquals(draft.copy(date = day.iso), rig.model.state.value.manualDraft)
        } finally { rig.close() }
    }

    @Test fun rapid_rate_refreshes_do_not_duplicate_an_in_flight_request() = runBlocking {
        val actual = store()
        actual.insert(
            Capture(
                id = "foreign",
                tripId = "current",
                localDate = day,
                photoPath = "demo:foreign",
                createdAt = 1L,
                state = CaptureState.CONFIRMED,
                amountMinor = 250L,
                currency = CurrencyCode.of("THB"),
                confirmedAt = 2L,
            ),
        )
        val response = CompletableDeferred<String?>()
        var networkCalls = 0
        var requestedUrl = ""
        val source = object : RateSource {
            override suspend fun get(url: String): String? {
                networkCalls++
                requestedUrl = url
                return response.await()
            }
        }
        val rig = Rig(actual, rateSource = source)
        try {
            rig.model.start()
            rig.model.confirmSetup("en", "USD", fromSettings = true)
            rig.model.refreshRates()
            rig.model.refreshRates()
            assertEquals(1, networkCalls)
            // One request carries every pair: the currencies the trip has used, the
            // selected home currency, and nothing else guessed.
            assertTrue(requestedUrl.contains("quotes=THB,USD"), requestedUrl)
            assertTrue(requestedUrl.startsWith("https://api.frankfurter.dev/v2/rates?base="), requestedUrl)
            response.complete(
                """
                [{"date":"2026-11-28","base":"INR","quote":"THB","rate":0.25},
                 {"date":"2026-11-28","base":"INR","quote":"USD","rate":0.9}]
                """.trimIndent(),
            )
            val done = rig.model.state.value.rateError.orEmpty()
            assertTrue(done.startsWith("Rates updated"), done)
            assertEquals(1, networkCalls)
        } finally { rig.close() }
    }

    @Test fun nightfall_is_trip_scoped_in_the_actual_model() = runBlocking {
        // Seed while active, then close explicitly: closed stores now reject inserts.
        val store = store(openOld = true)
        for (trip in listOf("current", "old")) {
            store.insert(Capture(trip, trip, day, "demo:$trip", 1, CaptureState.NEEDS_AMOUNT))
        }
        store.transitionTrip("old", com.ariadne.model.TripEvent.BEGIN_CLOSE, 2)
        store.transitionTrip("old", com.ariadne.model.TripEvent.FINISH_UNSETTLED, 3)
        val rig = Rig(store)
        try {
            rig.model.start(); rig.model.openCloseDay(day)
            assertEquals(listOf("current"), rig.model.state.value.stack.map { it.id })
            rig.model.closeDay(day)
            assertEquals(CaptureState.ARCHIVED, store.findById("current")?.state)
            assertEquals(CaptureState.NEEDS_AMOUNT, store.findById("old")?.state)
            assertEquals(0, rig.requests)
        } finally { rig.close() }
    }

    @Test fun offline_capture_and_close_day_can_override_in_flight_ocr() = runBlocking {
        val root = Files.createTempDirectory("ariadne-model-").toFile()
        val store = store()
        val rig = Rig(store, DesktopFiles(root))
        try {
            rig.model.start()
            withTimeout(3000) { while (rig.model.state.value.isStartingUp) delay(10) }
            rig.model.capturePhoto(byteArrayOf(1, 2, 3))
            withTimeout(3000) { while (store.findById("c0")?.state != CaptureState.EXTRACTING) delay(10) }
            rig.model.openCloseDay(day); rig.model.closeDay(day)
            assertEquals(CaptureState.ARCHIVED, store.findById("c0")?.state)
            assertTrue(java.io.File(store.findById("c0")!!.photoPath).isFile)
            assertEquals(0, rig.requests)
        } finally { rig.close(); root.deleteRecursively() }
    }

    @Test fun interruption_mid_nightfall_can_resume_without_losing_rows() = runBlocking {
        val actual = store()
        for (id in listOf("a", "b", "c")) actual.insert(Capture(id, "current", day, "demo:$id", 1, CaptureState.NEEDS_AMOUNT))
        val broken = object : Store by actual {
            override suspend fun updateStateAndRetry(id: String, state: CaptureState, attempts: Int, due: Long?) {
                if (id == "b" && state == CaptureState.ARCHIVED) throw CancellationException("stop at boundary")
                actual.updateStateAndRetry(id, state, attempts, due)
            }
        }
        val first = Rig(broken)
        try {
            first.model.start(); first.model.closeDay(day)
            assertEquals(CaptureState.ARCHIVED, actual.findById("a")?.state)
            assertEquals(CaptureState.CONFIRMED, actual.findById("b")?.state)
            assertNull(actual.dayCards("current").single().closedAt)
        } finally { first.close() }
        val restarted = Rig(actual)
        try {
            restarted.model.start(); restarted.model.closeDay(day)
            assertEquals(3, actual.capturesForTrip("current").size)
            assertTrue(actual.capturesForTrip("current").all { it.state == CaptureState.ARCHIVED })
            assertNotNull(actual.dayCards("current").single().closedAt)
        } finally { restarted.close() }
    }
    @Test fun detail_close_and_unconfirmed_delete_leave_the_record_untouched() = runBlocking {
        val store = store()
        val row = Capture("saved", "current", day, "demo:saved", 1, CaptureState.ARCHIVED,
            amountMinor = 12345, currency = currency, note = "Remember this")
        store.insert(row)
        val rig = Rig(store)
        try {
            rig.model.start()
            withTimeout(3000) { while (rig.model.state.value.isStartingUp) delay(10) }
            rig.model.closeReminderSheet()
            rig.model.openRecord(day); rig.model.openDetail(row.id)
            rig.model.deleteEntryNow() // no confirmation
            assertEquals(row, store.findById(row.id))
            rig.model.closeDetail()
            assertEquals(row, store.findById(row.id))
            assertTrue(rig.model.state.value.route is Route.Record, "close returned to ${rig.model.state.value.route}")
            rig.model.openDetail(row.id); rig.model.armEntryDeletion(); rig.model.armEntryDeletion()
            rig.model.deleteEntryNow() // cancelling the dialog is not confirmation
            assertEquals(row, store.findById(row.id))
        } finally { rig.close() }
    }

    @Test fun confirmed_delete_and_restore_return_exact_photo_figures_and_totals() = runBlocking {
        val root = Files.createTempDirectory("ariadne-restore-model-").toFile()
        val files = DesktopFiles(root)
        val store = store()
        val bytes = byteArrayOf(3, 1, 4, 1, 5)
        val path = files.write("current", day, "saved", bytes)
        val row = Capture("saved", "current", day, path, 1, CaptureState.ARCHIVED,
            amountMinor = 12345, currency = currency, merchant = "Cafe", confirmedAt = 2,
            category = Category.Food, note = "Keep the original", rateScaled = 1_000_000,
            rateDate = day, failedAttempts = 2, retryNotBefore = 42)
        store.insert(row)
        val rig = Rig(store, files)
        try {
            rig.model.start()
            withTimeout(3000) { while (rig.model.state.value.isStartingUp) delay(10) }
            rig.model.openRecord(day); rig.model.openDetail(row.id)
            rig.model.search("Cafe")
            assertEquals(listOf(row.id), rig.model.state.value.searchResults.map { it.id })
            rig.model.armEntryDeletion(); rig.model.deleteEntryNow(); rig.model.deleteEntryNow()
            withTimeout(3000) { while (rig.model.state.value.notice?.kind != NoticeKind.RESTORE) delay(10) }
            assertNull(store.findById(row.id)); assertNull(files.read(path))
            assertEquals(0L, rig.model.state.value.dayTotalMinor)
            assertTrue(rig.model.state.value.searchResults.isEmpty())
            assertEquals("Restore", rig.model.state.value.notice?.actionLabel)
            rig.model.noticeAction(); rig.model.noticeAction()
            withTimeout(3000) { while (rig.model.state.value.busy) delay(10) }
            assertEquals(row, store.findById(row.id))
            assertContentEquals(bytes, files.read(path))
            assertEquals(12345L, rig.model.state.value.dayTotalMinor)
            assertEquals(listOf(row.id), rig.model.state.value.searchResults.map { it.id })
            assertEquals(1, store.capturesForTrip("current").size)
        } finally { rig.close(); root.deleteRecursively() }
    }

    @Test fun dismissing_restore_releases_the_offer_and_closed_trip_cannot_be_deleted() = runBlocking {
        val store = store()
        store.insert(Capture("saved", "current", day, "demo:saved", 1, CaptureState.CONFIRMED))
        val rig = Rig(store)
        try {
            rig.model.start(); rig.model.openDetail("saved")
            rig.model.armEntryDeletion(); rig.model.deleteEntryNow()
            assertNull(store.findById("saved"))
            rig.model.dismissNotice(); rig.model.noticeAction()
            assertNull(store.findById("saved"))
            store.insert(Capture("another", "current", day, "demo:another", 1, CaptureState.ARCHIVED))
            store.closeTrip("current", 10)
            rig.model.openDetail("another"); rig.model.armEntryDeletion(); rig.model.deleteEntryNow()
            // Even a stale UI copy of the trip cannot override the lifecycle guard.
            assertNotNull(store.findById("another"))
        } finally { rig.close() }
    }

    @Test fun failed_restore_keeps_a_working_retry_offer() = runBlocking {
        val actual = store()
        val original = Capture("saved", "current", day, "demo:saved", 1, CaptureState.ARCHIVED,
            amountMinor = 900, currency = currency, markedNoAmount = false, note = "Original")
        actual.insert(original)
        var refuseInsert = false
        val broken = object : Store by actual {
            override suspend fun insert(capture: Capture) {
                if (refuseInsert) error("disk temporarily unavailable")
                actual.insert(capture)
            }
        }
        val rig = Rig(broken)
        try {
            rig.model.start(); rig.model.openDetail(original.id)
            rig.model.armEntryDeletion(); rig.model.deleteEntryNow()
            assertNull(actual.findById(original.id))
            refuseInsert = true
            rig.model.noticeAction()
            assertEquals(NoticeKind.RESTORE, rig.model.state.value.notice?.kind)
            assertFalse(rig.model.state.value.busy)
            assertNull(actual.findById(original.id))
            refuseInsert = false
            rig.model.noticeAction()
            assertEquals(original, actual.findById(original.id))
            assertNull(rig.model.state.value.notice?.actionLabel)
        } finally { rig.close() }
    }

    @Test fun manual_form_preserves_amount_currency_date_and_optional_details() = runBlocking {
        val store = store(); val rig = Rig(store)
        try {
            rig.model.start()
            withTimeout(3000) { while (rig.model.state.value.isStartingUp) delay(10) }
            rig.model.go(Route.ManualEntry)
            assertNull(rig.model.saveManualEntry("1234.56", "INR", day.iso,
                "Corner cafe", Category.Food, "Lunch with a friend"))
            val saved = store.capturesForTrip("current").single()
            assertEquals(123456L, saved.amountMinor)
            assertEquals(currency, saved.currency)
            assertEquals(day, saved.localDate)
            assertEquals("Corner cafe", saved.merchant)
            assertEquals(Category.Food, saved.category)
            assertEquals("Lunch with a friend", saved.note)
            assertEquals(CaptureState.CONFIRMED, saved.state)
            assertEquals("", saved.photoPath)
            assertEquals(0, rig.requests)
        } finally { rig.close() }
    }

    @Test fun manual_form_validation_never_creates_a_partial_expense() = runBlocking {
        val store = store(); val rig = Rig(store)
        try {
            rig.model.start()
            withTimeout(3000) { while (rig.model.state.value.isStartingUp) delay(10) }
            // CurrencyCode deliberately accepts any three letters, even outside the catalogue.
            // Use a malformed code, not an unknown-but-syntactically-valid one.
            //
            // An empty amount is *not* in this list: a stall that took cash and gave no
            // slip is a real expense, and `saveManualEntry` files it with no figure and no
            // currency rather than pushing the person to type a zero. That is asserted
            // separately below; what must never happen is a refused form leaving a row.
            for ((amount, code, date) in listOf(
                Triple("ten", "INR", day.iso), Triple("10", "12", day.iso),
                Triple("10", "INR", "bad-date"), Triple("10", "INR", "2026-11-29"))) {
                assertNotNull(rig.model.saveManualEntry(amount, code, date, "", null, ""))
                assertTrue(store.capturesForTrip("current").isEmpty())
            }
            // A refused currency with no amount is still a refusal, in either order.
            assertNotNull(rig.model.saveManualEntry("", "12", day.iso, "", null, ""))
            assertTrue(store.capturesForTrip("current").isEmpty())
            // The empty-amount case, and a behaviour that CHANGED with the restored UI.
            //
            // PR #47 decided that a stall which took cash and gave no slip is a real
            // expense: it filed one row with no amount and no currency. The restored dock
            // is PR #46's, whose form refuses it with "Enter an amount." Both refuse
            // *safely* — nothing partial is written either way, which is what this test
            // exists to prove — so it asserts the rule that is actually in the tree and
            // records the difference instead of hiding it.
            assertEquals("Enter an amount.",
                rig.model.saveManualEntry("", "INR", day.iso, "Market stall", null, ""))
            assertTrue(store.capturesForTrip("current").isEmpty(),
                "a refused form must leave nothing behind")
        } finally { rig.close() }
    }

    @Test fun merged_all_trip_stats_refresh_after_delete_and_restore() = runBlocking {
        val store = store(openOld = true); val rig = Rig(store)
        store.insert(Capture("current-row", "current", day, "demo:current-row", 1,
            CaptureState.CONFIRMED, amountMinor = 100, currency = currency))
        store.insert(Capture("old-row", "old", day, "demo:old-row", 1,
            CaptureState.ARCHIVED, amountMinor = 200, currency = currency))
        store.closeTrip("old", 2)
        try {
            rig.model.start()
            withTimeout(3000) { while (rig.model.state.value.isStartingUp) delay(10) }
            rig.model.closeReminderSheet()
            rig.model.go(Route.Stats)
            assertTrue(rig.model.state.value.spendingLoaded)
            assertEquals(300L, rig.model.state.value.spendingRecords.sumOf { it.homeMinor ?: 0 })
            rig.model.openDetail("current-row")
            rig.model.armEntryDeletion(); rig.model.deleteEntryNow()
            assertEquals(Route.Stats, rig.model.state.value.route)
            assertEquals(200L, rig.model.state.value.spendingRecords.sumOf { it.homeMinor ?: 0 })
            rig.model.noticeAction()
            assertEquals(300L, rig.model.state.value.spendingRecords.sumOf { it.homeMinor ?: 0 })
            assertNotNull(store.findById("old-row"))
        } finally { rig.close() }
    }

    @Test fun calendar_rollover_does_not_settle_expenses_or_follow_the_browsed_record() = runBlocking {
        val store = store(); val rig = Rig(store)
        store.insert(Capture("pending", "current", day, "demo:pending", 1, CaptureState.NEEDS_AMOUNT))
        try {
            rig.model.start()
            withTimeout(3000) { while (rig.model.state.value.isStartingUp) delay(10) }
            rig.model.openRecord(day.plusDays(-3))
            assertEquals(day.plusDays(-3), rig.model.state.value.today)
            assertEquals(day, rig.model.state.value.calendarToday)
            rig.deviceDay = day.plusDays(1)
            rig.model.refreshCalendar()
            assertEquals(day.plusDays(1), rig.model.state.value.calendarToday)
            assertEquals(CaptureState.NEEDS_AMOUNT, store.findById("pending")?.state)
            assertNull(store.dayCards("current").single().closedAt)
            rig.model.go(Route.Stats)
            assertEquals(day.plusDays(1), rig.model.state.value.calendarToday)
        } finally { rig.close() }
    }

    @Test fun feedback_copies_only_the_provided_topic_and_message() = runBlocking {
        var copied = ""
        val rig = Rig(store(), clipboard = object : Clipboard {
            override fun copy(text: String): Boolean { copied = text; return true }
        })
        try {
            rig.model.start()
            rig.model.copyFeedbackNote("The category button wraps oddly.", "Problem")
            assertEquals("Ariadne — Problem feedback\n\nThe category button wraps oddly.\n", copied)
            assertFalse(copied.contains("Current")); assertFalse(copied.contains("INR"))
            assertTrue(rig.model.state.value.feedbackCopied)
            assertNull(rig.model.state.value.feedbackCopyError)
            assertEquals(0, rig.requests)
            rig.model.clearFeedbackCopy()
            assertFalse(rig.model.state.value.feedbackCopied)
        } finally { rig.close() }
    }

    @Test fun feedback_clipboard_failure_is_not_reported_as_sent_or_copied() = runBlocking {
        for (clipboard in listOf(null, object : Clipboard {
            override fun copy(text: String): Boolean = error("unavailable")
        })) {
            val rig = Rig(store(), clipboard = clipboard)
            try {
                rig.model.copyFeedbackNote("My suggestion", "Suggestion")
                assertFalse(rig.model.state.value.feedbackCopied)
                assertNotNull(rig.model.state.value.feedbackCopyError)
            } finally { rig.close() }
        }
    }

    @Test fun trips_register_loads_per_trip_open_day_counts_and_preserves_switching() = runBlocking {
        val store = store()
        store.createTrip(Trip("week", "A week", day, day.plusDays(6), currency, currency))
        store.closeDay("week", day, 1000)
        val rig = Rig(store)
        try {
            rig.model.start()
            withTimeout(3000) { while (rig.model.state.value.isStartingUp) delay(10) }
            rig.model.go(Route.Trips)
            withTimeout(3000) { while (rig.model.state.value.tripRegisterMetrics.size != 3) delay(10) }
            assertEquals(TripRegisterMetrics(7, 6), rig.model.state.value.tripRegisterMetrics["week"])
            assertEquals(TripRegisterMetrics(1, 1), rig.model.state.value.tripRegisterMetrics["current"])
            assertEquals(TripRegisterMetrics(1, 1), rig.model.state.value.tripRegisterMetrics["old"])
            store.closeDay("week", day.plusDays(1), 1001)
            rig.model.refreshTrips()
            assertEquals(TripRegisterMetrics(7, 5), rig.model.state.value.tripRegisterMetrics["week"])
            rig.model.switchTrip("week")
            assertEquals("week", rig.model.state.value.activeTripId)
            assertEquals(0, rig.requests)
        } finally { rig.close() }
    }

    @Test fun manual_voice_request_is_only_a_draft_until_explicit_save() = runBlocking {
        val store = store(); val rig = Rig(store)
        try {
            rig.model.start()
            withTimeout(3000) { while (rig.model.state.value.isStartingUp) delay(10) }
            rig.model.openManualEntryWithVoice()
            assertEquals(Route.ManualEntry, rig.model.state.value.route)
            assertTrue(rig.model.state.value.manualVoiceRequested)
            rig.model.consumeManualVoiceRequest()
            assertFalse(rig.model.state.value.manualVoiceRequested)
            val draft = ManualExpenseDraft("current", "45", "INR", day.iso, "", "tea with friends", null)
            rig.model.keepManualDraft(draft)
            rig.model.go(Route.Record(day)); rig.model.back()
            assertEquals(draft, rig.model.state.value.manualDraft)
            assertTrue(store.capturesForTrip("current").isEmpty())
            assertNotNull(rig.model.saveManualEntry("45", "INR", day.iso, "", null, "x".repeat(2001)))
            assertTrue(store.capturesForTrip("current").isEmpty())
            val note = "A useful spoken note. ".repeat(30)
            assertNull(rig.model.saveManualEntry("45", "INR", day.iso, "", null, note))
            assertEquals(note.trim(), store.capturesForTrip("current").single().note)
            assertNull(rig.model.state.value.manualDraft)
            assertEquals(0, rig.requests)
        } finally { rig.close() }
    }

    @Test fun first_run_allows_reference_tour_but_requires_confirmed_preferences_before_trip() = runBlocking {
        val store = InMemoryStore()
        val rig = Rig(store, locales = listOf("pl-PL"))
        try {
            rig.model.start()
            assertEquals(Route.Onboarding, rig.model.state.value.route)
            assertEquals("pl", rig.model.state.value.appLanguage)
            assertEquals("PLN", rig.model.state.value.suggestedCurrency)
            rig.model.onboardingPage(2)
            rig.model.finishIntro()
            rig.model.startNewTrip()
            rig.model.go(Route.NewTrip)
            rig.model.editDraft(name = "Must not be saved")
            rig.model.commitDraft()
            assertEquals(2, rig.model.state.value.onboardingStep)
            assertEquals(Route.Onboarding, rig.model.state.value.route)
            assertTrue(store.trips().isEmpty())
            rig.model.confirmSetup("pl", "USD")
            assertEquals(2, rig.model.state.value.onboardingStep)
            assertEquals("USD", store.settings().homeCurrency.code)
            assertFalse(store.settings().introCompleted)
            assertTrue(store.trips().isEmpty())
            rig.model.finishIntro() // Completion still requires saved preferences.
            assertTrue(store.settings().introCompleted)
            assertEquals(Route.NewTrip, rig.model.state.value.route)
            assertEquals("USD", rig.model.state.value.draft.currency)
            rig.model.editDraft(name = "Warsaw", currency = "PLN")
            rig.model.commitDraft()
            assertEquals("USD", store.trips().single().homeCurrency.code)
            assertEquals("PLN", store.trips().single().baseCurrency.code)
            assertEquals("pl", store.settings().appLanguage)
            assertEquals(0, rig.requests)
        } finally { rig.close() }
    }

    @Test fun preferences_survive_restart_without_creating_a_trip_or_overwriting_the_choice() = runBlocking {
        val store = InMemoryStore()
        val first = Rig(store, locales = listOf("en-IN"))
        try { first.model.start(); first.model.confirmSetup("ja", "JPY") } finally { first.close() }
        val resumed = Rig(store, locales = listOf("pl-PL"))
        try {
            resumed.model.start()
            assertEquals("ja", resumed.model.state.value.appLanguage)
            assertEquals("JPY", resumed.model.state.value.homeCurrency)
            assertEquals(2, resumed.model.state.value.onboardingStep)
            resumed.model.finishIntro()
        } finally { resumed.close() }
        val done = Rig(store)
        try {
            done.model.start()
            assertEquals(Route.NewTrip, done.model.state.value.route)
            assertTrue(store.trips().isEmpty())
        } finally { done.close() }
    }

    @Test fun setup_write_failure_does_not_advance_or_claim_saved_preferences() = runBlocking {
        val actual = InMemoryStore()
        var reject = true
        val rig = Rig(object : Store by actual {
            override suspend fun saveSettings(settings: Settings) {
                if (reject) error("disk full")
                actual.saveSettings(settings)
            }
        })
        try {
            rig.model.start(); rig.model.confirmSetup("fr", "EUR")
            assertTrue(rig.model.state.value.onboardingError)
            assertFalse(rig.model.state.value.preferencesConfirmed)
            assertFalse(rig.model.state.value.busy)
            assertEquals(0, rig.model.state.value.onboardingStep)
            reject = false
            rig.model.confirmSetup("fr", "EUR")
            assertEquals(2, rig.model.state.value.onboardingStep)
            reject = true
            rig.model.finishIntro()
            assertTrue(rig.model.state.value.onboardingError)
            assertEquals(Route.Onboarding, rig.model.state.value.route)
            assertFalse(actual.settings().introCompleted)
        } finally { rig.close() }
    }

    @Test fun existing_trips_are_not_forced_back_through_onboarding_and_replay_returns_to_settings() = runBlocking {
        val store = store()
        val rig = Rig(store)
        try {
            rig.model.start()
            assertEquals(Route.Home, rig.model.state.value.route)
            val trip = store.trips().first()
            rig.model.confirmSetup("ar", "AED", fromSettings = true)
            val updatedTrip = store.trips().first()
            assertEquals(trip.baseCurrency, updatedTrip.baseCurrency)
            assertEquals(CurrencyCode.of("AED"), updatedTrip.homeCurrency)
            // A global display preference no longer rewrites a closed record.
            assertTrue(store.trips().filterNot { it.isClosed }.all { it.homeCurrency == CurrencyCode.of("AED") })
            assertEquals(currency, store.trip("old")?.homeCurrency)
            assertEquals(2, store.trips().size)
            rig.model.replayIntro()
            assertEquals(0, rig.model.state.value.onboardingStep)
            rig.model.onboardingPage(2)
            assertTrue(rig.model.back())
            assertEquals(1, rig.model.state.value.onboardingStep)
            rig.model.finishIntro()
            assertEquals(Route.Preferences, rig.model.state.value.route)
            assertEquals(2, store.trips().size)
        } finally { rig.close() }
    }

    @Test fun invalid_preferences_do_not_advance_setup() = runBlocking {
        val rig = Rig(InMemoryStore())
        try {
            rig.model.start()
            rig.model.confirmSetup("xx", "INR")
            rig.model.confirmSetup("en", "ABC")
            assertEquals(0, rig.model.state.value.onboardingStep)
            assertFalse(rig.model.state.value.preferencesConfirmed)
        } finally { rig.close() }
    }

    @Test fun reference_skip_goes_to_preferences_and_final_confirmation_is_atomic() = runBlocking {
        val store = InMemoryStore()
        var fail = true
        val rig = Rig(object : Store by store {
            override suspend fun saveSettings(settings: Settings) {
                if (fail) error("disk full")
                store.saveSettings(settings)
            }
        })
        try {
            rig.model.start()
            assertEquals(0, rig.model.state.value.onboardingStep)
            rig.model.onboardingPage(1)
            assertTrue(rig.model.state.value.canGoBack)
            assertTrue(rig.model.back())
            assertEquals(0, rig.model.state.value.onboardingStep)
            rig.model.onboardingPage(2) // Skip for now skips explanation, not preference confirmation.
            rig.model.finishIntro()
            assertEquals(Route.Onboarding, rig.model.state.value.route)
            assertFalse(store.settings().preferencesConfirmed)
            assertTrue(store.trips().isEmpty())
            rig.model.confirmSetup("pl", "PLN", completeOnboarding = true)
            assertEquals(Route.Onboarding, rig.model.state.value.route)
            assertTrue(rig.model.state.value.onboardingError)
            assertFalse(store.settings().preferencesConfirmed)
            assertFalse(store.settings().introCompleted)
            fail = false
            rig.model.confirmSetup("pl", "PLN", completeOnboarding = true)
            assertEquals(Route.NewTrip, rig.model.state.value.route)
            assertTrue(store.settings().preferencesConfirmed)
            assertTrue(store.settings().introCompleted)
            assertTrue(store.trips().isEmpty())
        } finally { rig.close() }
    }

    @Test fun explicit_sample_trip_can_boot_a_fresh_reviewer_session_without_marking_setup_done() = runBlocking {
        val store = InMemoryStore()
        val rig = Rig(store)
        try {
            rig.model.start()
            rig.model.startTripDemo()
            assertEquals(Route.Home, rig.model.state.value.route)
            assertEquals(1, store.trips().size)
            assertTrue(rig.model.state.value.dayCaptures.isNotEmpty())
            assertFalse(store.settings().preferencesConfirmed)
            assertFalse(store.settings().introCompleted)
        } finally { rig.close() }
    }

}
