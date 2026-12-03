package com.ariadne.app

import com.ariadne.model.Capture
import com.ariadne.model.LocalDay
import com.ariadne.model.Money
import com.ariadne.model.ShareCodes
import com.ariadne.model.Traveller
import com.ariadne.model.TravellerEntry
import com.ariadne.model.TravellerShare
import com.ariadne.model.Trip
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException


internal class ShareState {

    internal fun AppModel.exportDataImpl(exporter: DataArchiveExporter?) {
        if (exporter == null) {
            say("Data export is not available in this build.")
            return
        }
        if (_state.value.busy) return
        scope.launch {
            _state.value = _state.value.copy(busy = true)
            try {
                val trips = store.trips()
                val days = trips.flatMap { store.dayCards(it.id) }
                val captures = trips.flatMap { store.capturesForTrip(it.id) }
                val travellers = trips.flatMap { store.travellers(it.id) }
                val rates = store.allRates()
                val photoEntries = mutableMapOf<String, String>()
                val archiveFiles = mutableListOf<ArchiveFile>()
                captures.forEach { capture ->
                    val path = capture.photoPath
                    if (path.isNotBlank() && !path.startsWith("demo:") && files != null) {
                        val photo = files.read(path)
                            ?: error("Receipt photo ${capture.id} could not be read; no archive was saved.")
                        val entryName =
                            "photos/${archiveSafeName(capture.tripId)}/${archiveSafeName(capture.id)}.jpg"
                        photoEntries[capture.id] = entryName
                        archiveFiles += ArchiveFile(entryName, photo)
                    }
                }
                val exportSettings = store.settings()
                archiveFiles += ArchiveFile(
                    "data/ariadne.json",
                    DataArchiveZip.manifest(exportSettings, trips, days, captures, rates, photoEntries, travellers, trips.flatMap { store.recordLines(it.id) })
                        .encodeToByteArray(),
                )
                archiveFiles += ArchiveFile(
                    "data/trips.csv",
                    DataArchiveZip.tripsCsv(trips).encodeToByteArray(),
                )
                archiveFiles += ArchiveFile(
                    "data/captures.csv",
                    DataArchiveZip.capturesCsv(captures, photoEntries).encodeToByteArray(),
                )
                archiveFiles += ArchiveFile(
                    "data/days.csv",
                    DataArchiveZip.daysCsv(days).encodeToByteArray(),
                )
                archiveFiles += ArchiveFile(
                    "README.txt",
                    (
                        "Ariadne local archive. Structured data is in data/ariadne.json and CSV files. " +
                            "Receipt images, when available, are in photos/."
                        ).encodeToByteArray(),
                )
                val bytes = DataArchiveZip.encode(archiveFiles)
                val saved = exporter.saveZip("ariadne-export-${clock.today().iso}.zip", bytes)
                if (saved) say("Your Ariadne archive is ready.")
            } catch (failure: CancellationException) {
                throw failure
            } catch (failure: Exception) {
                report(failure)
                say(failure.message ?: "The data archive could not be created.")
            } finally {
                _state.value = _state.value.copy(busy = false)
            }
        }
    }

    internal fun AppModel.importDataImpl(exporter: DataArchiveExporter?) {
        if (exporter == null || !exporter.canImportZip) {
            say("Archive restore is not available in this build.")
            return
        }
        if (_state.value.busy) return
        scope.launch {
            _state.value = _state.value.copy(busy = true)
            try {
                val bytes = exporter.pickZip()
                if (bytes != null) {
                    restoreArchiveBytesLocked(bytes)
                }
            } catch (failure: CancellationException) {
                throw failure
            } catch (failure: Exception) {
                report(failure)
                say(failure.message ?: "The archive could not be restored.")
            } finally {
                _state.value = _state.value.copy(busy = false)
            }
        }
    }

    internal fun AppModel.importArchiveBytesImpl(bytes: ByteArray) {
        if (_state.value.busy) return
        scope.launch {
            _state.value = _state.value.copy(busy = true)
            try {
                restoreArchiveBytesLocked(bytes)
            } catch (failure: CancellationException) {
                throw failure
            } catch (failure: Exception) {
                report(failure)
                say(failure.message ?: "The archive could not be restored.")
            } finally {
                _state.value = _state.value.copy(busy = false)
            }
        }
    }

    internal suspend fun AppModel.restoreArchiveBytesLockedImpl(bytes: ByteArray) {
        val decoded = DataArchiveCodec.decodeArchive(bytes)
        photoLifecycle.replaceFromArchive(decoded)
        lastDeleted = null
        loadRates()
        settings = store.settings()
        val suggestion = OnboardingPreferences.suggest(preferredLocales)
        val trips = store.trips()
        val activeOpen = trips.firstOrNull { !it.isClosed }
        _state.value = _state.value.copy(
            history = emptyList(),
            appLanguage = SetupLanguage.of(settings.appLanguage)?.tag ?: suggestion.language,
            homeCurrency = settings.homeCurrency.code,
            suggestedCurrency = suggestion.currency,
            preferencesConfirmed = settings.preferencesConfirmed,
            introCompleted = settings.introCompleted,
            onboardingStep = if (settings.preferencesConfirmed) 2 else 0,
            theme = settings.theme,
            displayName = settings.displayName,
            reminder = settings.reminder.normalised(),
            reminderAsked = settings.reminderAsked,
            trips = trips,
            deleteArmed = false,
        )
        if (settings.reminder.enabled) {
            armSystemReminder(settings.reminder)
            _state.value = _state.value.copy(reminderNote = currentReminderNote())
        }
        val targetTrip = activeOpen ?: trips.firstOrNull()
        if (targetTrip != null) {
            bindTrip(targetTrip, offerReminder = false)
        } else {
            val today = clock.today()
            index.rebuild(emptyList())
            _state.value = _state.value.copy(
                trip = null,
                activeTripId = null,
                today = today,
                dayCards = emptyList(),
                dayCaptures = emptyList(),
                dayCapturesAll = emptyMap(),
                travellers = emptyList(),
                route = if (settings.preferencesConfirmed && settings.introCompleted) Route.NewTrip
                    else startRoute(hasAnyTrip = false, hasOpenTrip = false),
                draft = TripDraft(
                    startIso = today.iso,
                    endIso = today.plusDays(6).iso,
                    currency = settings.baseCurrency.code,
                ),
            )
        }
        refreshCalendar()
        loadSpendingRecords()
        runCatching { extraction.drain() }.onFailure(::report)
        val tripCount = trips.size
        val entryCount = decoded.snapshot.captures.size
        say("Restored $tripCount ${if (tripCount == 1) "trip" else "trips"} and $entryCount ${if (entryCount == 1) "entry" else "entries"}.")
    }

    internal fun AppModel.archiveSafeNameImpl(value: String): String =
        value.filter { it.isLetterOrDigit() || it == '-' || it == '_' }.ifBlank { "record" }

    internal fun AppModel.tripCardExportFailedImpl(failure: Exception) {
        report(failure)
        say("The Trip Card image could not be saved.")
    }

    internal fun AppModel.exportBusinessPdfImpl(exporter: DataArchiveExporter?) {
        val trip = _state.value.trip ?: return
        if (exporter?.canExportBusinessPdf != true) { say("PDF export is unavailable on this device."); return }
        if (_state.value.busy) return
        scope.launch {
            _state.value = _state.value.copy(busy = true)
            try {
                val rows = store.capturesForTrip(trip.id).filter { it.countsTowardTotal && it.hasAmount }
                    .sortedWith(compareBy<Capture> { it.localDate.iso }.thenBy { it.createdAt }.thenBy { it.id })
                require(rows.size <= 200) { "PDF reports are limited to 200 expenses." }
                var totalBytes = 0L
                val entries = rows.map { capture ->
                    val sourceBytes = if (capture.photoPresent || capture.photoPath.isNotBlank()) {
                        require(capture.photoPath.isNotBlank() && !capture.photoPath.startsWith("demo:")) {
                            "A receipt has no exportable photo."
                        }
                        files?.read(capture.photoPath) ?: error("A receipt photo could not be read; PDF was not saved.")
                    } else null
                    val bytes = sourceBytes?.let { exporter.prepareBusinessPdfReceipt(it) }
                    totalBytes += bytes?.size ?: 0
                    require(totalBytes <= 64L * 1024 * 1024) { "Prepared receipt photos exceed the 64 MB PDF limit." }
                    BusinessPdfEntry(capture, bytes)
                }
                val saved = exporter.saveBusinessPdf("ariadne-${archiveSafeName(trip.name)}-expenses.pdf", trip.name, entries)
                say(if (saved) "Expense report saved locally." else "PDF save cancelled or unavailable.")
            } catch (failure: CancellationException) { throw failure }
            catch (failure: Exception) { report(failure); say(failure.message ?: "The PDF report could not be saved.") }
            finally { _state.value = _state.value.copy(busy = false) }
        }
    }

    internal fun AppModel.exportBusinessCsvImpl(exporter: DataArchiveExporter?) {
        val trip = _state.value.trip ?: return
        if (exporter == null) { say("File export is unavailable here."); return }
        if (_state.value.busy) return
        scope.launch {
            _state.value = _state.value.copy(busy = true)
            try {
                val rows = store.capturesForTrip(trip.id)
                val text = com.ariadne.model.LedgerExport.businessCsv(rows)
                val saved = exporter.saveText("ariadne-${archiveSafeName(trip.name)}-expenses.csv", text, "text/csv")
                say(if (saved) "Expense spreadsheet saved locally." else "Save cancelled or unavailable.")
            } catch (failure: CancellationException) { throw failure }
            catch (failure: Exception) { report(failure); say("The expense spreadsheet could not be saved.") }
            finally { _state.value = _state.value.copy(busy = false) }
        }
    }

    internal fun AppModel.exportTripTextImpl(exporter: DataArchiveExporter?, csv: Boolean) {
        val trip = _state.value.trip ?: return
        if (exporter == null) { say("File export is unavailable here. Copy the text ledger instead."); return }
        scope.launch {
            try {
                val rows = store.capturesForTrip(trip.id)
                val text = if (csv) com.ariadne.model.LedgerExport.csv(rows) else
                    tripCardText()
                val saved = exporter.saveText("ariadne-${archiveSafeName(trip.name)}.${if (csv) "csv" else "txt"}",
                    text, if (csv) "text/csv" else "text/plain")
                say(if (saved) "Ledger saved locally." else "Save cancelled or unavailable.")
            } catch (failure: CancellationException) { throw failure }
            catch (failure: Exception) { report(failure); say("The ledger could not be saved.") }
        }
    }

    internal fun AppModel.clearFeedbackCopyImpl() {
        _state.value = _state.value.copy(feedbackCopied = false, feedbackCopyError = null)
    }

    internal fun AppModel.copyFeedbackNoteImpl(message: String = "", topic: String = "General") {
        val note = buildString {
            appendLine("Ariadne — ${topic.take(40)} feedback")
            appendLine()
            appendLine(message.trim().take(2000).ifBlank { "What I was doing:\nWhat happened:\nWhat I expected:" })
        }
        val copied = runCatching { clipboard?.copy(note) == true }.getOrDefault(false)
        _state.value = _state.value.copy(feedbackCopied = copied,
            feedbackCopyError = if (copied) null else "Clipboard unavailable. You can select and copy your note below.")
    }

/**
     * Puts the card text on the system clipboard.
     *
     * The clipboard is a platform thing, so it arrives through the same optional
     * interface as the camera and the file system. With no implementation the
     * label simply never flips, which is honest: nothing was copied.
     */
    internal fun AppModel.copyCardToClipboardImpl() {
        val text = tripCardText()
        if (text.isEmpty()) return
        val copied = clipboard?.copy(text) == true
        _state.value = _state.value.copy(cardCopied = copied)
    }

    internal fun AppModel.tripCodeImpl(): String? {
        val trip = _state.value.trip ?: return null
        return runCatching {
            ShareCodes.encodeTrip(
                ShareCodes.Plan(
                    start = trip.startDate,
                    end = trip.endDate,
                    baseCurrency = trip.baseCurrency,
                    budgetMinor = trip.budgetMinor,
                ),
            )
        }.getOrNull()
    }

/**
     * True when the trip has a budget that a code cannot carry.
     *
     * Thirty-two bits of minor units is about four crore; a budget above that is left
     * out of the code rather than rounded, and the sharing page says so instead of
     * letting the other phone quietly acquire a cheaper trip.
     */
    internal fun AppModel.tripCodeDroppedBudgetImpl(): Boolean {
        val trip = _state.value.trip ?: return false
        if (trip.budgetMinor == null) return false
        val code = tripCode() ?: return false
        return ShareCodes.decodeTripOrNull(code)?.budgetMinor == null
    }

    internal fun AppModel.copyTripCodeImpl() {
        val code = tripCode() ?: return
        val copied = clipboard?.copy(code) == true
        _state.value = _state.value.copy(codeCopied = copied)
        if (copied) say("The trip code is on the clipboard.")
    }

/**
     * The line that hands one day's figures to somebody else.
     *
     * Only a finished day, and only amounts the person confirmed: a photograph still
     * waiting for a figure is not a figure to hand over. Null when the day has nothing
     * in it, which is a real answer and one the page states.
     */
    internal fun AppModel.ledgerCodeForImpl(day: LocalDay): String? {
        val trip = _state.value.trip ?: return null
        val captures = _state.value.dayCapturesAll[day.iso].orEmpty()
            .filter { it.countsTowardTotal }
            .filter { it.amountMinor != null && it.currency != null }
        if (captures.isEmpty()) return null
        val name = settings.displayName.trim().ifEmpty { "me" }
        return runCatching {
            ShareCodes.encodeLedger(
                ShareCodes.Ledger(
                    traveller = name,
                    entries = captures.map { capture ->
                        ShareCodes.Entry(
                            day = capture.localDate,
                            amountMinor = capture.amountMinor ?: 0L,
                            currency = capture.currency ?: trip.baseCurrency,
                            category = capture.category,
                            merchantInitials = initialsOf(capture.merchant),
                        )
                    },
                ),
            )
        }.getOrNull()
    }

    internal fun AppModel.copyLedgerCodeImpl(day: LocalDay) {
        val code = ledgerCodeFor(day)
        if (code == null) {
            // A button that copies nothing and says nothing is the one thing this app
            // does not do. Say why there is no line to hand over.
            say("That day has no confirmed figures to hand over yet.")
            return
        }
        val copied = clipboard?.copy(code) == true
        _state.value = _state.value.copy(codeCopied = copied)
        if (copied) say("The day is on the clipboard — send the whole line.")
    }

    internal fun AppModel.openJoinTripImpl() {
        _state.value = _state.value.copy(joinCode = "", joinName = "", joinPlan = null, joinError = null)
        go(Route.JoinTrip)
    }

    internal fun AppModel.editJoinCodeImpl(text: String) {
        _state.value = _state.value.copy(
            joinCode = text,
            joinPlan = ShareCodes.decodeTripOrNull(text),
            joinError = ShareCodes.tripProblem(text),
        )
    }

    internal fun AppModel.editJoinNameImpl(text: String) {
        _state.value = _state.value.copy(joinName = text)
    }

/**
     * Creates the trip the code describes.
     *
     * A joined trip is an ordinary trip in every respect - it gets its own day cards,
     * its own shutter and its own card - because the plan is data, not a subscription.
     * Nothing here will ever update when the other phone does something.
     */
    internal fun AppModel.joinTripImpl() {
        val plan = _state.value.joinPlan ?: return
        val name = _state.value.joinName.trim().ifEmpty { "the shared trip" }
        scope.launch {
            val trip = Trip(
                receiptRequiredCategories = com.ariadne.model.ReceiptPolicy.newTripDefaults,
                id = newId(),
                name = name,
                startDate = plan.start,
                endDate = plan.end,
                baseCurrency = plan.baseCurrency,
                homeCurrency = settings.homeCurrency,
                budgetMinor = plan.budgetMinor,
            )
            runCatching {
                store.createTrip(trip)
                _state.value = _state.value.copy(joinCode = "", joinName = "", joinPlan = null, joinError = null)
                bindTrip(trip)
                // The join page is behind this trip now, not under it: Back from Home
                // should leave the app, not offer to join the same trip again.
                _state.value = _state.value.copy(history = emptyList())
                say("Joined “$name”. The plan is yours now — nothing syncs.")
            }.onFailure(::report)
        }
    }

    internal fun AppModel.openHandoffImpl() {
        _state.value = _state.value.copy(ledgerPaste = "", ledgerPreview = null, ledgerError = null, codeCopied = false)
        go(Route.Handoff)
    }

    internal fun AppModel.editLedgerPasteImpl(text: String) {
        _state.value = _state.value.copy(
            ledgerPaste = text,
            ledgerPreview = ShareCodes.decodeLedgerOrNull(text),
            ledgerError = ShareCodes.ledgerProblem(text),
        )
    }

/**
     * Stores a traveller's figures beside this trip.
     *
     * The same line pasted twice is refused by its fingerprint rather than added
     * twice: a code can be handed over more than once, and a doubled total is the
     * first thing that would make this feature untrustworthy.
     */
    internal fun AppModel.addPastedLedgerImpl() {
        val trip = _state.value.trip ?: return
        if (trip.isClosed) { say("Reopen the trip before changing traveller entries."); return }
        val ledger = _state.value.ledgerPreview ?: return
        val fingerprint = ShareCodes.fingerprint(_state.value.ledgerPaste)
        scope.launch {
            runCatching {
                if (store.travellerByCode(trip.id, fingerprint) != null) {
                    _state.value = _state.value.copy(ledgerError = "That ledger is already on this trip.")
                    return@runCatching
                }
                val traveller = Traveller(
                    id = newId(),
                    tripId = trip.id,
                    name = ledger.traveller,
                    addedAt = clock.nowMillis(),
                    codeFingerprint = fingerprint,
                    entries = ledger.entries.map { entry ->
                        TravellerEntry(
                            day = entry.day,
                            amountMinor = entry.amountMinor,
                            currency = entry.currency,
                            category = entry.category,
                            merchantInitials = entry.merchantInitials,
                        )
                    },
                )
                store.addTraveller(traveller)
                _state.value = _state.value.copy(ledgerPaste = "", ledgerPreview = null, ledgerError = null)
                loadTravellers(trip)
                say("${ledger.traveller}’s figures are here — ${ledger.entries.size} lines.")
            }.onFailure(::report)
        }
    }

    internal fun AppModel.removeTravellerImpl(id: String) {
        val trip = _state.value.trip ?: return
        if (trip.isClosed) { say("Reopen the trip before changing traveller entries."); return }
        scope.launch {
            runCatching {
                val name = _state.value.travellers.firstOrNull { it.id == id }?.name
                store.removeTraveller(id)
                loadTravellers(trip)
                if (name != null) say("$name’s figures are off the trip.")
            }.onFailure(::report)
        }
    }

    internal fun AppModel.initialsOfImpl(merchant: String?): String? {
        val words = merchant.orEmpty().split(' ', '-', '.', ',', '/').filter { it.isNotBlank() }
        if (words.isEmpty()) return null
        return words.take(2).joinToString("") { word -> word.first().uppercase() }
    }

/**
     * Converts somebody else's figures into the trip's money for one window.
     *
     * The same rule as the record's own total, in the same place: an amount with no
     * rate is named in its own currency and is never added to one in another.
     */
    internal fun AppModel.sharesForImpl(
        travellers: List<Traveller>,
        trip: Trip,
        day: LocalDay?,
    ): List<TravellerShare> = travellers.mapNotNull { traveller ->
        val entries = traveller.entriesOn(day)
        if (entries.isEmpty()) return@mapNotNull null
        var base = 0L
        val unconverted = mutableMapOf<String, Long>()
        entries.forEach { entry ->
            val conversion = fx.convert(
                Money.ofMinor(entry.amountMinor),
                entry.currency,
                trip.baseCurrency,
                entry.day,
            )
            if (conversion.applied) {
                base += conversion.amount.minorUnits
            } else {
                unconverted[entry.currency.code] = (unconverted[entry.currency.code] ?: 0L) + entry.amountMinor
            }
        }
        TravellerShare(traveller = traveller, baseMinor = base, unconverted = unconverted)
    }

    internal suspend fun AppModel.loadTravellersImpl(trip: Trip) {
        val travellers = runCatching { store.travellers(trip.id) }.getOrDefault(emptyList())
        _state.value = _state.value.copy(
            travellers = travellers,
            travellerShares = sharesFor(travellers, trip, null),
            travellerSharesForDay = sharesFor(travellers, trip, _state.value.today),
        )
        loadTripDays(trip)
    }

}