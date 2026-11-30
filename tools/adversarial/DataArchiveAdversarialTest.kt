package com.ariadne.audit

import com.ariadne.app.*
import com.ariadne.core.time.Clock
import com.ariadne.desktop.DesktopFiles
import com.ariadne.extract.*
import com.ariadne.model.*
import com.ariadne.queue.*
import com.ariadne.search.SearchIndex
import com.ariadne.store.*
import java.nio.file.Files
import kotlinx.coroutines.*
import kotlin.test.*

class DataArchiveAdversarialTest {
    private val day = LocalDay.of(2026, 11, 28)
    private val inr = CurrencyCode.of("INR")
    private val thb = CurrencyCode.of("THB")

    private fun clock() = object : Clock {
        override fun nowMillis() = 1_700_000_000_000L
        override fun today() = day
        override fun hourOf(millis: Long) = 19
        override fun minuteOf(millis: Long) = 30
    }

    @Test fun export_and_restore_round_trips_open_and_closed_trips_photos_rates_travellers_and_audit() = runBlocking {
        val srcRoot = Files.createTempDirectory("ariadne-archive-src-").toFile()
        val dstRoot = Files.createTempDirectory("ariadne-archive-dst-").toFile()
        try {
            val srcStore = InMemoryStore()
            val srcFiles = DesktopFiles(srcRoot)
            srcStore.saveSettings(
                Settings(
                    appLanguage = "en",
                    preferencesConfirmed = true,
                    introCompleted = true,
                    baseCurrency = inr,
                    homeCurrency = inr,
                    theme = Settings.Theme.DARK,
                    displayName = "Meera",
                    reminder = Reminder(enabled = true, hour = 21, minute = 15),
                    reminderAsked = true,
                ),
            )
            srcStore.upsertRate(Rate(thb, inr, day, 2_500_000L))

            val openTrip = Trip(
                id = "trip_open",
                name = "Chennai & Bangkok",
                startDate = day,
                endDate = day.plusDays(2),
                baseCurrency = inr,
                homeCurrency = inr,
                place = "Bangkok",
                budgetMinor = 500_000L,
                receiptRequiredCategories = setOf(Category.Lodging),
                lastPaymentMethod = PaymentMethod.CARD,
            )
            srcStore.createTrip(openTrip)
            val photoBytes = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 1, 2, 3, 4, 0xFF.toByte(), 0xD9.toByte())
            val writtenPhotoPath = srcFiles.write("trip_open", day, "cap_photo", photoBytes)
            srcStore.insert(
                Capture(
                    id = "cap_photo",
                    tripId = "trip_open",
                    localDate = day,
                    photoPath = writtenPhotoPath,
                    createdAt = 100L,
                    state = CaptureState.CONFIRMED,
                    amountMinor = 8_000L,
                    currency = thb,
                    merchant = "Night \"Market\" \\\n Kiosk",
                    extractionConfidence = 0.91,
                    confirmedAt = 120L,
                    category = Category.Food,
                    note = "Pad Thai\twith lime",
                    rateScaled = 2_500_000L,
                    rateDate = day,
                    photoPresent = true,
                    photoHash = 42L,
                    paymentMethod = PaymentMethod.CARD,
                    reimbursable = true,
                ),
            )
            srcStore.insert(
                Capture(
                    id = "cap_demo",
                    tripId = "trip_open",
                    localDate = day,
                    photoPath = "demo:CHAI_GLASS",
                    createdAt = 130L,
                    state = CaptureState.CONFIRMED,
                    amountMinor = 4_000L,
                    currency = inr,
                    merchant = "Chai Stall",
                    confirmedAt = 140L,
                ),
            )
            srcStore.closeDay("trip_open", day, 150L)
            srcStore.addTraveller(
                Traveller(
                    id = "trav_1",
                    tripId = "trip_open",
                    name = "Arjun",
                    addedAt = 160L,
                    codeFingerprint = "fp_arjun",
                    entries = listOf(TravellerEntry(day, 12_000L, inr, Category.Transport, "AT", 7)),
                ),
            )

            val closedTrip = Trip(
                id = "trip_closed",
                name = "Pondicherry",
                startDate = day.plusDays(-5),
                endDate = day.plusDays(-4),
                baseCurrency = inr,
                homeCurrency = inr,
            )
            srcStore.createTrip(closedTrip)
            srcStore.insert(
                Capture(
                    id = "cap_closed",
                    tripId = "trip_closed",
                    localDate = day.plusDays(-5),
                    photoPath = "",
                    createdAt = 50L,
                    state = CaptureState.CONFIRMED,
                    amountMinor = 25_000L,
                    currency = inr,
                    merchant = "Baker Street",
                    confirmedAt = 60L,
                    rateFrozen = true,
                ),
            )
            srcStore.closeTrip("trip_closed", 200L)

            val srcScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            val srcOutbox = Outbox(srcStore) { 1000L }
            val srcExtraction = ExtractionService(
                object : TextRecognizer { override suspend fun recognize(imagePath: String) = OcrResult.Failure("off") },
                srcStore, srcOutbox, { ReceiptParser(it) }, { inr }, Dispatchers.Unconfined, parentScope = srcScope,
            )
            var srcSeq = 0
            val srcModel = AppModel(srcStore, srcOutbox, srcExtraction, SearchIndex(), files = srcFiles, clock = clock(), scope = srcScope, newId = { "s${srcSeq++}" })
            var exportedZip: ByteArray? = null
            srcModel.exportData(object : DataArchiveExporter {
                override suspend fun saveZip(fileName: String, bytes: ByteArray): Boolean {
                    exportedZip = bytes
                    return true
                }
            })
            withTimeout(5_000L) {
                while (srcModel.state.value.busy) delay(10)
            }
            val zipBytes = assertNotNull(exportedZip)
            srcExtraction.close()
            srcScope.cancel()

            // Restore into a separate store + directory that already contains unrelated data.
            val dstStore = InMemoryStore()
            val dstFiles = DesktopFiles(dstRoot)
            dstStore.createTrip(Trip("old_local", "To Be Replaced", day, day, inr, inr))
            val stalePath = dstFiles.write("old_local", day, "stale_cap", byteArrayOf(9, 9, 9))
            dstStore.insert(Capture("stale_cap", "old_local", day, stalePath, 1L, CaptureState.CONFIRMED, amountMinor = 100L, currency = inr))

            val dstScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            val dstOutbox = Outbox(dstStore) { 1000L }
            val dstExtraction = ExtractionService(
                object : TextRecognizer { override suspend fun recognize(imagePath: String) = OcrResult.Failure("off") },
                dstStore, dstOutbox, { ReceiptParser(it) }, { inr }, Dispatchers.Unconfined, parentScope = dstScope,
            )
            var dstSeq = 0
            val dstModel = AppModel(dstStore, dstOutbox, dstExtraction, SearchIndex(), files = dstFiles, clock = clock(), scope = dstScope, newId = { "d${dstSeq++}" })
            dstModel.start()
            withTimeout(5_000L) {
                while (dstModel.state.value.isStartingUp) delay(10)
            }
            dstModel.importData(object : DataArchiveExporter {
                override val canImportZip: Boolean = true
                override suspend fun saveZip(fileName: String, bytes: ByteArray): Boolean = false
                override suspend fun pickZip(): ByteArray = zipBytes
            })
            withTimeout(5_000L) {
                while (dstModel.state.value.busy) delay(10)
            }
            assertNull(dstModel.state.value.failureNote, dstModel.state.value.failureNote)

            assertNull(dstStore.trip("old_local"), "Previous local trip must be replaced by archive")
            assertNull(dstFiles.read(stalePath), "Previous local receipt photo must be cleaned up")

            assertEquals(Settings.Theme.DARK, dstStore.settings().theme)
            assertEquals("Meera", dstStore.settings().displayName)
            assertEquals(listOf(Rate(thb, inr, day, 2_500_000L)), dstStore.allRates())

            val restoredOpen = assertNotNull(dstStore.trip("trip_open"))
            assertEquals("Bangkok", restoredOpen.place)
            assertEquals(PaymentMethod.CARD, restoredOpen.lastPaymentMethod)
            assertTrue(dstStore.dayCards("trip_open").first { it.localDate == day }.isClosed)
            assertEquals(1, dstStore.travellers("trip_open").size)
            assertEquals("Arjun", dstStore.travellers("trip_open").single().name)

            val restoredPhotoCap = assertNotNull(dstStore.findById("cap_photo"))
            assertEquals("Night \"Market\" \\\n Kiosk", restoredPhotoCap.merchant)
            assertEquals("Pad Thai\twith lime", restoredPhotoCap.note)
            assertEquals(true, restoredPhotoCap.reimbursable)
            assertContentEquals(photoBytes, dstFiles.read(restoredPhotoCap.photoPath))

            val restoredDemoCap = assertNotNull(dstStore.findById("cap_demo"))
            assertEquals("demo:CHAI_GLASS", restoredDemoCap.photoPath)

            val restoredClosed = assertNotNull(dstStore.trip("trip_closed"))
            assertTrue(restoredClosed.isClosed)
            assertEquals(TripPhase.CLOSED, restoredClosed.phase)
            assertEquals(25_000L, assertNotNull(dstStore.findById("cap_closed")).amountMinor)
            assertTrue(dstStore.recordLines("trip_closed").isNotEmpty())
            assertEquals("trip_open", dstModel.state.value.trip?.id)

            dstExtraction.close()
            dstScope.cancel()
        } finally {
            srcRoot.deleteRecursively()
            dstRoot.deleteRecursively()
        }
    }

    @Test fun archive_decoder_rejects_traversal_crc_tampering_missing_photos_and_unknown_formats() {
        val traversalZip = DataArchiveZip.encode(
            listOf(ArchiveFile("../escaped.json", """{"format":"ariadne-export-v1"}""".encodeToByteArray())),
        )
        assertFailsWith<IllegalArgumentException> { DataArchiveCodec.decodeArchive(traversalZip) }

        val validManifest = DataArchiveZip.manifest(
            settings = Settings(),
            trips = listOf(Trip("t1", "Trip", day, day, inr, inr)),
            days = emptyList(),
            captures = listOf(Capture("c1", "t1", day, "t1/${day.iso}/c1.jpg", 1L, CaptureState.CONFIRMED)),
            rates = emptyList(),
            photoEntries = mapOf("c1" to "photos/t1/c1.jpg"),
        )
        // Missing referenced photo entry inside ZIP must fail before touching storage.
        val missingPhotoZip = DataArchiveZip.encode(
            listOf(ArchiveFile("data/ariadne.json", validManifest.encodeToByteArray())),
        )
        assertFailsWith<IllegalArgumentException> { DataArchiveCodec.decodeArchive(missingPhotoZip) }

        // Corrupting a byte inside a valid ZIP must fail CRC-32 verification.
        val goodZip = DataArchiveZip.encode(
            listOf(
                ArchiveFile("data/ariadne.json", validManifest.encodeToByteArray()),
                ArchiveFile("photos/t1/c1.jpg", byteArrayOf(1, 2, 3, 4)),
            ),
        )
        val tampered = goodZip.copyOf()
        val jsonIndex = tampered.decodeToString().indexOf("Trip")
        assertTrue(jsonIndex > 0)
        tampered[jsonIndex] = 'X'.code.toByte()
        assertFailsWith<IllegalArgumentException> { DataArchiveCodec.decodeArchive(tampered) }

        // Unknown format version must be refused.
        val futureZip = DataArchiveZip.encode(
            listOf(ArchiveFile("data/ariadne.json", """{"format":"ariadne-export-v99"}""".encodeToByteArray())),
        )
        assertFailsWith<IllegalArgumentException> { DataArchiveCodec.decodeArchive(futureZip) }
    }
}
