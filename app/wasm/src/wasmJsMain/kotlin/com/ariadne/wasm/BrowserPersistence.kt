package com.ariadne.wasm

import com.ariadne.app.DataArchiveCodec
import com.ariadne.app.DataArchiveZip
import com.ariadne.app.SetupLanguage
import com.ariadne.model.Capture
import com.ariadne.model.CaptureState
import com.ariadne.model.CurrencyCatalog
import com.ariadne.model.CurrencyCode
import com.ariadne.model.DayCard
import com.ariadne.model.LocalDay
import com.ariadne.model.PaymentMethod
import com.ariadne.model.PhotoEvidence
import com.ariadne.model.Rate
import com.ariadne.model.RecordLine
import com.ariadne.model.Settings
import com.ariadne.model.Traveller
import com.ariadne.model.Trip
import com.ariadne.model.TripEvent
import com.ariadne.model.TripTransition
import com.ariadne.store.InMemoryStore
import com.ariadne.store.Store
import com.ariadne.store.StoreSnapshot
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Durable IndexedDB persistence for the browser build.
 *
 * Wraps [InMemoryStore] so domain semantics and integrity checks remain identical to
 * every other target, while persisting the full `ariadne-export-v1` manifest into
 * IndexedDB (`ariadne-browser-v1` / `state` / `record`) after every write. Falls back
 * cleanly to in-memory storage if IndexedDB is blocked (for example in strict private
 * browsing modes).
 */
internal class BrowserPersistentStore(
    private val memory: InMemoryStore = InMemoryStore(),
) : Store by memory {
    private val loadMutex = Mutex()
    private val writeMutex = Mutex()
    private var loaded = false

    private suspend fun ensureLoaded() {
        if (loaded) return
        loadMutex.withLock {
            if (loaded) return
            val raw = idbGetText("state", "record")
            if (raw.isNotBlank()) {
                val restored = runCatching { DataArchiveCodec.parseManifest(raw).snapshot }.getOrNull()
                if (restored != null) {
                    memory.replaceWithSnapshot(restored)
                    loaded = true
                    return
                }
            }
            // Migrate legacy first-run localStorage preferences when no IndexedDB snapshot exists yet.
            val base = memory.settings()
            val fields = readLegacySetupPreferences().split('|')
            if (fields.size == 4 &&
                SetupLanguage.of(fields[0]) != null &&
                CurrencyCatalog.of(fields[1]) != null &&
                fields[2] in listOf("0", "1") &&
                fields[3] in listOf("0", "1")
            ) {
                val migrated = base.copy(
                    appLanguage = fields[0],
                    homeCurrency = CurrencyCode.of(fields[1]),
                    baseCurrency = CurrencyCode.of(fields[1]),
                    preferencesConfirmed = fields[2] == "1",
                    introCompleted = fields[2] == "1" && fields[3] == "1",
                )
                memory.saveSettings(migrated)
                loaded = true
                persistNow()
                return
            }
            loaded = true
        }
    }

    private suspend fun persistNow() {
        writeMutex.withLock {
            val settings = memory.settings()
            val trips = memory.trips()
            val days = trips.flatMap { memory.dayCards(it.id) }
            val captures = trips.flatMap { memory.capturesForTrip(it.id) }
            val rates = memory.allRates()
            val travellers = trips.flatMap { memory.travellers(it.id) }
            val records = trips.flatMap { memory.recordLines(it.id) }
            val photoEntries = captures.mapNotNull { capture ->
                val p = capture.photoPath
                if (p.isNotBlank() && !p.startsWith("demo:")) capture.id to "photos/${capture.tripId}/${capture.id}.jpg" else null
            }.toMap()
            val json = DataArchiveZip.manifest(
                settings = settings,
                trips = trips,
                days = days,
                captures = captures,
                rates = rates,
                photoEntries = photoEntries,
                travellers = travellers,
                records = records,
            )
            idbPutText("state", "record", json)
            if (SetupLanguage.of(settings.appLanguage) != null) {
                writeLegacySetupPreferences(
                    listOf(
                        settings.appLanguage,
                        settings.homeCurrency.code,
                        if (settings.preferencesConfirmed) "1" else "0",
                        if (settings.introCompleted) "1" else "0",
                    ).joinToString("|"),
                )
            }
        }
    }

    override suspend fun settings(): Settings {
        ensureLoaded()
        return memory.settings()
    }

    override suspend fun saveSettings(settings: Settings) {
        ensureLoaded()
        memory.saveSettings(settings)
        persistNow()
    }

    override suspend fun trips(): List<Trip> {
        ensureLoaded()
        return memory.trips()
    }

    override suspend fun trip(id: String): Trip? {
        ensureLoaded()
        return memory.trip(id)
    }

    override suspend fun activeTrip(): Trip? {
        ensureLoaded()
        return memory.activeTrip()
    }

    override suspend fun createTrip(trip: Trip) {
        ensureLoaded()
        memory.createTrip(trip)
        persistNow()
    }

    override suspend fun updateTrip(trip: Trip) {
        ensureLoaded()
        memory.updateTrip(trip)
        persistNow()
    }

    override suspend fun transitionTrip(id: String, event: TripEvent, at: Long, reason: String): TripTransition {
        ensureLoaded()
        val result = memory.transitionTrip(id, event, at, reason)
        if (result is TripTransition.Accepted) persistNow()
        return result
    }

    override suspend fun deleteTrip(id: String) {
        ensureLoaded()
        memory.deleteTrip(id)
        persistNow()
    }

    override suspend fun insert(capture: Capture) {
        ensureLoaded()
        memory.insert(capture)
        persistNow()
    }

    override suspend fun updateState(id: String, state: CaptureState) {
        ensureLoaded()
        memory.updateState(id, state)
        persistNow()
    }

    override suspend fun updateStateAndRetry(id: String, state: CaptureState, attempts: Int, due: Long?) {
        ensureLoaded()
        memory.updateStateAndRetry(id, state, attempts, due)
        persistNow()
    }

    override suspend fun updateDetails(
        id: String,
        amountMinor: Long?,
        currencyCode: String?,
        merchant: String?,
        markedNoAmount: Boolean,
        confirmedAt: Long?,
    ) {
        ensureLoaded()
        memory.updateDetails(id, amountMinor, currencyCode, merchant, markedNoAmount, confirmedAt)
        persistNow()
    }

    override suspend fun updateDetail(
        id: String,
        amountMinor: Long?,
        currencyCode: String?,
        merchant: String?,
        category: String?,
        note: String?,
    ) {
        ensureLoaded()
        memory.updateDetail(id, amountMinor, currencyCode, merchant, category, note)
        persistNow()
    }

    override suspend fun recordRate(id: String, rateScaled: Long?, rateDate: String?) {
        ensureLoaded()
        memory.recordRate(id, rateScaled, rateDate)
        persistNow()
    }

    override suspend fun recordRetry(id: String, failedAttempts: Int, notBefore: Long?) {
        ensureLoaded()
        memory.recordRetry(id, failedAttempts, notBefore)
        persistNow()
    }

    override suspend fun savePhotoEvidence(id: String, path: String, evidence: PhotoEvidence) {
        ensureLoaded()
        memory.savePhotoEvidence(id, path, evidence)
        persistNow()
    }

    override suspend fun reviewIntegrity(id: String, reviewKey: String?) {
        ensureLoaded()
        memory.reviewIntegrity(id, reviewKey)
        persistNow()
    }

    override suspend fun setPayment(tripId: String, captureId: String?, method: PaymentMethod) {
        ensureLoaded()
        memory.setPayment(tripId, captureId, method)
        persistNow()
    }

    override suspend fun setReimbursable(id: String, value: Boolean?) {
        ensureLoaded()
        memory.setReimbursable(id, value)
        persistNow()
    }

    override suspend fun recordOcrQuality(id: String, confidence: Double?, batchEligible: Boolean) {
        ensureLoaded()
        memory.recordOcrQuality(id, confidence, batchEligible)
        persistNow()
    }

    override suspend fun recordUnsettled(id: String, unsettled: Boolean) {
        ensureLoaded()
        memory.recordUnsettled(id, unsettled)
        persistNow()
    }

    override suspend fun delete(id: String) {
        ensureLoaded()
        memory.delete(id)
        persistNow()
    }

    override suspend fun deleteRecorded(id: String, at: Long) {
        ensureLoaded()
        memory.deleteRecorded(id, at)
        persistNow()
    }

    override suspend fun findById(id: String): Capture? {
        ensureLoaded()
        return memory.findById(id)
    }

    override suspend fun openCaptures(): List<Capture> {
        ensureLoaded()
        return memory.openCaptures()
    }

    override suspend fun capturesForDay(tripId: String, day: LocalDay): List<Capture> {
        ensureLoaded()
        return memory.capturesForDay(tripId, day)
    }

    override suspend fun capturesForTrip(tripId: String): List<Capture> {
        ensureLoaded()
        return memory.capturesForTrip(tripId)
    }

    override suspend fun confirmedForTrip(tripId: String): List<Capture> {
        ensureLoaded()
        return memory.confirmedForTrip(tripId)
    }

    override suspend fun capturesReadyForExtraction(nowMillis: Long): List<Capture> {
        ensureLoaded()
        return memory.capturesReadyForExtraction(nowMillis)
    }

    override suspend fun nextReadyForExtraction(now: Long): Capture? {
        ensureLoaded()
        return memory.nextReadyForExtraction(now)
    }

    override suspend fun nextRetryAt(): Long? {
        ensureLoaded()
        return memory.nextRetryAt()
    }

    override suspend fun staleExtractions(): List<Capture> {
        ensureLoaded()
        return memory.staleExtractions()
    }

    override suspend fun dayCards(tripId: String): List<DayCard> {
        ensureLoaded()
        return memory.dayCards(tripId)
    }

    override suspend fun closeDay(tripId: String, day: LocalDay, at: Long) {
        ensureLoaded()
        memory.closeDay(tripId, day, at)
        persistNow()
    }

    override suspend fun reopenDay(tripId: String, day: LocalDay) {
        ensureLoaded()
        memory.reopenDay(tripId, day)
        persistNow()
    }

    override suspend fun allRates(): List<Rate> {
        ensureLoaded()
        return memory.allRates()
    }

    override suspend fun upsertRate(rate: Rate) {
        ensureLoaded()
        memory.upsertRate(rate)
        persistNow()
    }

    override suspend fun deleteRate(base: CurrencyCode, quote: CurrencyCode) {
        ensureLoaded()
        memory.deleteRate(base, quote)
        persistNow()
    }

    override suspend fun travellers(tripId: String): List<Traveller> {
        ensureLoaded()
        return memory.travellers(tripId)
    }

    override suspend fun travellerByCode(tripId: String, fingerprint: String): Traveller? {
        ensureLoaded()
        return memory.travellerByCode(tripId, fingerprint)
    }

    override suspend fun addTraveller(traveller: Traveller) {
        ensureLoaded()
        memory.addTraveller(traveller)
        persistNow()
    }

    override suspend fun removeTraveller(id: String) {
        ensureLoaded()
        memory.removeTraveller(id)
        persistNow()
    }

    override suspend fun recordLines(tripId: String): List<RecordLine> {
        ensureLoaded()
        return memory.recordLines(tripId)
    }

    override suspend fun canEdit(id: String): Boolean {
        ensureLoaded()
        return memory.canEdit(id)
    }

    override suspend fun categoryTotals(tripId: String): List<com.ariadne.model.CategoryTotal> {
        ensureLoaded()
        return memory.categoryTotals(tripId)
    }

    override suspend fun closeTrip(id: String, at: Long) {
        ensureLoaded()
        memory.closeTrip(id, at)
        persistNow()
    }

    override suspend fun replaceWithSnapshot(snapshot: StoreSnapshot) {
        loadMutex.withLock {
            loaded = true
            memory.replaceWithSnapshot(snapshot)
        }
        persistNow()
    }
}

internal suspend fun idbGetText(storeName: String, key: String): String =
    suspendCancellableCoroutine { cont ->
        idbGetRaw(storeName, key) { value ->
            if (cont.isActive) cont.resume(value)
        }
    }

internal suspend fun idbPutText(storeName: String, key: String, value: String): Boolean =
    suspendCancellableCoroutine { cont ->
        idbPutRaw(storeName, key, value) { ok ->
            if (cont.isActive) cont.resume(ok)
        }
    }

internal suspend fun idbDeleteKey(storeName: String, key: String): Boolean =
    suspendCancellableCoroutine { cont ->
        idbDeleteRaw(storeName, key) { ok ->
            if (cont.isActive) cont.resume(ok)
        }
    }

internal suspend fun idbListKeys(storeName: String): List<String> =
    suspendCancellableCoroutine { cont ->
        idbKeysRaw(storeName) { joined ->
            if (cont.isActive) {
                cont.resume(if (joined.isEmpty()) emptyList() else joined.split('\n').filter { it.isNotEmpty() })
            }
        }
    }

@OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
@JsFun(
    """(storeName, key, onDone) => {
  try {
    if (typeof indexedDB === 'undefined') { onDone(''); return; }
    const req = indexedDB.open('ariadne-browser-v1', 1);
    req.onupgradeneeded = () => {
      const db = req.result;
      if (!db.objectStoreNames.contains('state')) db.createObjectStore('state');
      if (!db.objectStoreNames.contains('photos')) db.createObjectStore('photos');
    };
    req.onerror = () => onDone('');
    req.onsuccess = () => {
      try {
        const db = req.result;
        const tx = db.transaction(storeName, 'readonly');
        const getReq = tx.objectStore(storeName).get(key);
        getReq.onsuccess = () => {
          const val = typeof getReq.result === 'string' ? getReq.result : '';
          db.close();
          onDone(val);
        };
        getReq.onerror = () => { db.close(); onDone(''); };
      } catch (_) { onDone(''); }
    };
  } catch (_) { onDone(''); }
}""",
)
private external fun idbGetRaw(storeName: String, key: String, onDone: (String) -> Unit)

@OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
@JsFun(
    """(storeName, key, value, onDone) => {
  try {
    if (typeof indexedDB === 'undefined') { onDone(false); return; }
    const req = indexedDB.open('ariadne-browser-v1', 1);
    req.onupgradeneeded = () => {
      const db = req.result;
      if (!db.objectStoreNames.contains('state')) db.createObjectStore('state');
      if (!db.objectStoreNames.contains('photos')) db.createObjectStore('photos');
    };
    req.onerror = () => onDone(false);
    req.onsuccess = () => {
      try {
        const db = req.result;
        const tx = db.transaction(storeName, 'readwrite');
        tx.objectStore(storeName).put(value, key);
        tx.oncomplete = () => { db.close(); onDone(true); };
        tx.onerror = () => { db.close(); onDone(false); };
        tx.onabort = () => { db.close(); onDone(false); };
      } catch (_) { onDone(false); }
    };
  } catch (_) { onDone(false); }
}""",
)
private external fun idbPutRaw(storeName: String, key: String, value: String, onDone: (Boolean) -> Unit)

@OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
@JsFun(
    """(storeName, key, onDone) => {
  try {
    if (typeof indexedDB === 'undefined') { onDone(false); return; }
    const req = indexedDB.open('ariadne-browser-v1', 1);
    req.onupgradeneeded = () => {
      const db = req.result;
      if (!db.objectStoreNames.contains('state')) db.createObjectStore('state');
      if (!db.objectStoreNames.contains('photos')) db.createObjectStore('photos');
    };
    req.onerror = () => onDone(false);
    req.onsuccess = () => {
      try {
        const db = req.result;
        const tx = db.transaction(storeName, 'readwrite');
        tx.objectStore(storeName).delete(key);
        tx.oncomplete = () => { db.close(); onDone(true); };
        tx.onerror = () => { db.close(); onDone(false); };
        tx.onabort = () => { db.close(); onDone(false); };
      } catch (_) { onDone(false); }
    };
  } catch (_) { onDone(false); }
}""",
)
private external fun idbDeleteRaw(storeName: String, key: String, onDone: (Boolean) -> Unit)

@OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
@JsFun(
    """(storeName, onDone) => {
  try {
    if (typeof indexedDB === 'undefined') { onDone(''); return; }
    const req = indexedDB.open('ariadne-browser-v1', 1);
    req.onupgradeneeded = () => {
      const db = req.result;
      if (!db.objectStoreNames.contains('state')) db.createObjectStore('state');
      if (!db.objectStoreNames.contains('photos')) db.createObjectStore('photos');
    };
    req.onerror = () => onDone('');
    req.onsuccess = () => {
      try {
        const db = req.result;
        const tx = db.transaction(storeName, 'readonly');
        const keysReq = tx.objectStore(storeName).getAllKeys();
        keysReq.onsuccess = () => {
          const list = Array.isArray(keysReq.result) ? keysReq.result.map(String).join('\n') : '';
          db.close();
          onDone(list);
        };
        keysReq.onerror = () => { db.close(); onDone(''); };
      } catch (_) { onDone(''); }
    };
  } catch (_) { onDone(''); }
}""",
)
private external fun idbKeysRaw(storeName: String, onDone: (String) -> Unit)

@OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
private fun readLegacySetupPreferences(): String = js("(() => { try { return localStorage.getItem('ariadne.setup.v1') || ''; } catch (_) { return ''; } })()")

@OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
private fun writeLegacySetupPreferences(value: String): Unit = js("(() => { try { localStorage.setItem('ariadne.setup.v1', value); } catch (_) { } })()")
