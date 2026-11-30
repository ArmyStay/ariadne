package com.ariadne.app

import com.ariadne.model.Capture
import com.ariadne.model.CaptureIntegrity
import com.ariadne.model.CaptureState
import com.ariadne.model.Category
import com.ariadne.model.CurrencyCode
import com.ariadne.model.DayCard
import com.ariadne.model.LocalDay
import com.ariadne.model.PaymentMethod
import com.ariadne.model.Rate
import com.ariadne.model.RecordLine
import com.ariadne.model.Reminder
import com.ariadne.model.Settings
import com.ariadne.model.Traveller
import com.ariadne.model.TravellerEntry
import com.ariadne.model.Trip
import com.ariadne.model.TripPhase
import com.ariadne.store.PhotoPaths
import com.ariadne.store.StoreSnapshot

/**
 * Validated local archive decoded from `ariadne-export-v1`.
 *
 * Kept Compose-free and plugin-free so `tools/adversarial-check.sh` can exercise it
 * directly against corrupted, truncated, path-traversing, and multi-trip archives.
 */
public data class DecodedDataArchive(
    public val snapshot: StoreSnapshot,
    /** Capture ID -> archive photo entry path (for example `photos/trip_1/cap_1.jpg`). */
    public val photoEntries: Map<String, String>,
    /** Archive photo entry path -> raw JPEG/PNG bytes from inside the ZIP. */
    public val photos: Map<String, ByteArray>,
)

public object DataArchiveCodec {
    public const val MAX_ARCHIVE_BYTES: Int = 128 * 1024 * 1024
    private const val MAX_ENTRY_BYTES: Int = 20 * 1024 * 1024
    private const val MAX_ENTRIES: Int = 4_096

    /** Unpacks a stored (method 0) Ariadne ZIP archive, verifying sizes, paths, and CRC-32s. */
    public fun decodeZip(bytes: ByteArray): Map<String, ByteArray> {
        require(bytes.size in 22..MAX_ARCHIVE_BYTES) { "The selected file is not a valid Ariadne ZIP archive." }
        val eocdOffset = findEndOfCentralDirectory(bytes)
            ?: throw IllegalArgumentException("The selected file is not a valid ZIP archive.")
        val entryCount = read16(bytes, eocdOffset + 10)
        require(entryCount in 1..MAX_ENTRIES) { "The archive entry count is invalid." }
        val centralSize = read32(bytes, eocdOffset + 12)
        val centralOffset = read32(bytes, eocdOffset + 16)
        require(centralOffset >= 0 && centralSize >= 0 && centralOffset + centralSize <= eocdOffset.toLong()) {
            "The ZIP central directory is truncated or corrupt."
        }

        val files = LinkedHashMap<String, ByteArray>(entryCount)
        var cursor = centralOffset.toInt()
        val centralEnd = (centralOffset + centralSize).toInt()
        var totalUnpacked = 0L
        repeat(entryCount) {
            require(cursor + 46 <= centralEnd) { "Truncated ZIP central directory header." }
            require(read32(bytes, cursor) == 0x02014b50L) { "Corrupt ZIP central directory signature." }
            val flags = read16(bytes, cursor + 8)
            require((flags and 0x0001) == 0) { "Encrypted ZIP archives are not supported." }
            val method = read16(bytes, cursor + 10)
            require(method == 0) { "Compressed ZIP entries are not supported; export an Ariadne archive directly." }
            val expectedCrc = read32(bytes, cursor + 16)
            val compressedSize = read32(bytes, cursor + 20)
            val uncompressedSize = read32(bytes, cursor + 24)
            require(compressedSize == uncompressedSize && uncompressedSize in 0..MAX_ENTRY_BYTES.toLong()) {
                "An archive entry exceeds the 20 MB safety bound."
            }
            val nameLen = read16(bytes, cursor + 28)
            val extraLen = read16(bytes, cursor + 30)
            val commentLen = read16(bytes, cursor + 32)
            val localOffset = read32(bytes, cursor + 42)
            val headerEnd = cursor + 46 + nameLen + extraLen + commentLen
            require(nameLen in 1..512 && headerEnd <= centralEnd) { "Corrupt ZIP entry filename." }
            val name = bytes.decodeToString(cursor + 46, cursor + 46 + nameLen)
            requireSafeArchiveEntryName(name)
            require(!files.containsKey(name)) { "Duplicate entry in archive: $name" }

            require(localOffset >= 0 && localOffset + 30 <= centralOffset) { "Invalid ZIP local header offset." }
            val local = localOffset.toInt()
            require(read32(bytes, local) == 0x04034b50L) { "Corrupt ZIP local file header." }
            val localMethod = read16(bytes, local + 8)
            require(localMethod == 0) { "Unsupported compression method in local header." }
            val localNameLen = read16(bytes, local + 26)
            val localExtraLen = read16(bytes, local + 28)
            val dataStart = local + 30L + localNameLen + localExtraLen
            val dataEnd = dataStart + uncompressedSize
            require(dataStart >= 0 && dataEnd <= centralOffset) { "Archive entry data overruns the ZIP boundary." }
            totalUnpacked += uncompressedSize
            require(totalUnpacked <= MAX_ARCHIVE_BYTES.toLong()) { "Unpacked archive exceeds safety limit." }

            val entryBytes = bytes.copyOfRange(dataStart.toInt(), dataEnd.toInt())
            require(crc32(entryBytes) == expectedCrc) { "Checksum mismatch in archive entry $name." }
            files[name] = entryBytes
            cursor = headerEnd
        }
        return files
    }

    /** Full archive decode: unpacks the ZIP, parses `data/ariadne.json`, and verifies every referenced photo exists. */
    public fun decodeArchive(bytes: ByteArray): DecodedDataArchive {
        val entries = decodeZip(bytes)
        val manifestBytes = entries["data/ariadne.json"]
            ?: throw IllegalArgumentException("This ZIP does not contain data/ariadne.json.")
        val parsed = parseManifest(manifestBytes.decodeToString())
        val photos = LinkedHashMap<String, ByteArray>()
        parsed.photoEntries.forEach { (captureId, entryName) ->
            requireSafeArchiveEntryName(entryName)
            require(entryName.startsWith("photos/")) { "Photo path for $captureId must stay under photos/." }
            val photoBytes = entries[entryName]
                ?: throw IllegalArgumentException("Archive is missing receipt photo $entryName.")
            require(photoBytes.isNotEmpty()) { "Receipt photo $entryName in archive is empty." }
            photos[entryName] = photoBytes
        }
        return DecodedDataArchive(
            snapshot = parsed.snapshot,
            photoEntries = parsed.photoEntries,
            photos = photos,
        )
    }

    /** Parses the `data/ariadne.json` manifest string directly (also used by browser storage). */
    public fun parseManifest(jsonText: String): DecodedDataArchive {
        require(jsonText.length <= 16 * 1024 * 1024) { "Archive manifest is too large." }
        val root = JsonReader(jsonText).readRootObject()
        val format = root.string("format")
        require(format == "ariadne-export-v1") { "Unsupported archive format: ${format ?: "unknown"}." }

        val settingsObj = root.objOrNull("settings")
        val settings = parseSettings(settingsObj)

        val trips = root.arrayOrEmpty("trips").map { item ->
            val obj = item.asObj()
            val id = obj.requiredSafeId("id")
            val name = obj.requiredString("name").take(120)
            require(name.isNotBlank()) { "Trip $id has an empty name." }
            val start = LocalDay.parseOrNull(obj.requiredString("startDate"))
                ?: throw IllegalArgumentException("Invalid trip startDate for $id.")
            val end = LocalDay.parseOrNull(obj.requiredString("endDate"))
                ?: throw IllegalArgumentException("Invalid trip endDate for $id.")
            require(end >= start) { "Trip $id ends before it starts." }
            val base = CurrencyCode.parseOrNull(obj.requiredString("baseCurrency"))
                ?: throw IllegalArgumentException("Unsupported base currency on trip $id.")
            val home = CurrencyCode.parseOrNull(obj.requiredString("homeCurrency"))
                ?: throw IllegalArgumentException("Unsupported home currency on trip $id.")
            val closedAt = obj.longOrNull("closedAt")
            val phase = obj.string("phase")?.let { raw ->
                TripPhase.entries.firstOrNull { it.name == raw }
                    ?: throw IllegalArgumentException("Unknown trip phase $raw.")
            } ?: if (closedAt != null) TripPhase.CLOSED else TripPhase.ACTIVE
            val requiredCategories = obj.arrayOrEmpty("receiptRequiredCategories")
                .mapNotNull { Category.ofOrNull(it.asStringOrNull()) }
                .toSet()
            val payment = obj.string("lastPaymentMethod")?.let { raw ->
                PaymentMethod.entries.firstOrNull { it.name == raw }
            }
            Trip(
                id = id,
                name = name,
                startDate = start,
                endDate = end,
                baseCurrency = base,
                homeCurrency = home,
                closedAt = if (phase == TripPhase.CLOSED) (closedAt ?: 0L) else null,
                place = obj.string("place")?.take(120),
                budgetMinor = obj.longOrNull("budgetMinor")?.takeIf { it >= 0L },
                receiptRequiredCategories = requiredCategories,
                lastPaymentMethod = payment,
                duplicateWindowMillis = (obj.longOrNull("duplicateWindowMillis") ?: CaptureIntegrity.DEFAULT_WINDOW_MILLIS).coerceAtLeast(0L),
                phase = phase,
            )
        }
        val tripById = trips.associateBy { it.id }
        require(tripById.size == trips.size) { "Archive contains duplicate trip IDs." }

        val days = root.arrayOrEmpty("days").map { item ->
            val obj = item.asObj()
            val tripId = obj.requiredSafeId("tripId")
            require(tripById.containsKey(tripId)) { "Day references unknown trip $tripId." }
            val date = LocalDay.parseOrNull(obj.requiredString("date"))
                ?: throw IllegalArgumentException("Invalid day date in archive.")
            DayCard(
                id = "${tripId}:${date.iso}",
                tripId = tripId,
                localDate = date,
                closedAt = obj.longOrNull("closedAt"),
            )
        }

        val photoEntries = LinkedHashMap<String, String>()
        val seenCaptureIds = HashSet<String>()
        val captures = root.arrayOrEmpty("captures").map { item ->
            val obj = item.asObj()
            val id = obj.requiredSafeId("id")
            require(seenCaptureIds.add(id)) { "Archive contains duplicate capture ID $id." }
            val tripId = obj.requiredSafeId("tripId")
            require(tripById.containsKey(tripId)) { "Capture $id references unknown trip $tripId." }
            val date = LocalDay.parseOrNull(obj.requiredString("date"))
                ?: throw IllegalArgumentException("Invalid date on capture $id.")
            val stateName = obj.requiredString("state")
            val state = CaptureState.entries.firstOrNull { it.name == stateName }
                ?: throw IllegalArgumentException("Unknown capture state $stateName on $id.")
            val currency = obj.string("currency")?.let { raw ->
                CurrencyCode.parseOrNull(raw) ?: throw IllegalArgumentException("Unsupported currency $raw on $id.")
            }
            val photoEntry = obj.string("photo")?.takeIf { it.isNotBlank() }
            if (photoEntry != null) {
                requireSafeArchiveEntryName(photoEntry)
                photoEntries[id] = photoEntry
            }
            val rawPhotoPath = obj.string("photoPath").orEmpty()
            val initialPhotoPath = when {
                photoEntry != null -> PhotoPaths.capturePath(tripId, date, id)
                rawPhotoPath.startsWith("demo:") -> rawPhotoPath.take(64)
                else -> ""
            }
            val photoHash = obj.string("photoHash")?.toLongOrNull() ?: obj.longOrNull("photoHash")
            val payment = obj.string("paymentMethod")?.let { raw ->
                PaymentMethod.entries.firstOrNull { it.name == raw }
            }
            Capture(
                id = id,
                tripId = tripId,
                localDate = date,
                photoPath = initialPhotoPath,
                createdAt = obj.requiredLong("createdAt"),
                state = if (state == CaptureState.EXTRACTING) CaptureState.QUEUED else state,
                amountMinor = obj.longOrNull("amountMinor"),
                currency = currency,
                merchant = obj.string("merchant")?.take(200),
                extractionConfidence = obj.doubleOrNull("extractionConfidence"),
                confirmedAt = obj.longOrNull("confirmedAt"),
                markedNoAmount = obj.boolOrDefault("markedNoAmount", false),
                category = Category.ofOrNull(obj.string("category")),
                note = obj.string("note")?.take(500),
                rateScaled = obj.longOrNull("rateScaled")?.takeIf { it > 0L },
                rateDate = LocalDay.parseOrNull(obj.string("rateDate")),
                failedAttempts = (obj.longOrNull("failedAttempts") ?: 0L).toInt().coerceIn(0, 100),
                retryNotBefore = obj.longOrNull("retryNotBefore"),
                photoHash = photoHash,
                photoPresent = obj.boolOrDefault("photoPresent", photoEntry != null),
                integrityReview = obj.string("integrityReview")?.take(400),
                paymentMethod = payment,
                reimbursable = obj.boolOrNull("reimbursable"),
                unsettled = obj.boolOrDefault("unsettled", false),
                batchEligible = obj.boolOrDefault("batchEligible", false),
                rateFrozen = obj.boolOrDefault("rateFrozen", false),
            )
        }

        val rates = root.arrayOrEmpty("rates").map { item ->
            val obj = item.asObj()
            val base = CurrencyCode.parseOrNull(obj.requiredString("base"))
                ?: throw IllegalArgumentException("Unsupported rate base currency.")
            val quote = CurrencyCode.parseOrNull(obj.requiredString("quote"))
                ?: throw IllegalArgumentException("Unsupported rate quote currency.")
            val date = LocalDay.parseOrNull(obj.requiredString("date"))
                ?: throw IllegalArgumentException("Invalid rate date.")
            val scaled = obj.requiredLong("rateScaled")
            require(scaled > 0L) { "Exchange rate must be positive." }
            Rate(base = base, quote = quote, date = date, rateScaled = scaled)
        }

        val travellers = root.arrayOrEmpty("travellers").map { item ->
            val obj = item.asObj()
            val id = obj.requiredSafeId("id")
            val tripId = obj.requiredSafeId("tripId")
            require(tripById.containsKey(tripId)) { "Traveller $id references unknown trip $tripId." }
            val entries = obj.arrayOrEmpty("entries").map { entryItem ->
                val e = entryItem.asObj()
                val day = LocalDay.parseOrNull(e.requiredString("day"))
                    ?: throw IllegalArgumentException("Invalid traveller entry date.")
                val currency = CurrencyCode.parseOrNull(e.requiredString("currency"))
                    ?: throw IllegalArgumentException("Unsupported traveller currency.")
                TravellerEntry(
                    day = day,
                    amountMinor = e.requiredLong("amountMinor"),
                    currency = currency,
                    category = Category.ofOrNull(e.string("category")),
                    merchantInitials = e.string("merchantInitials")?.take(16),
                    digest = (e.longOrNull("digest") ?: 0L).toInt(),
                )
            }
            Traveller(
                id = id,
                tripId = tripId,
                name = obj.requiredString("name").take(80),
                addedAt = obj.requiredLong("addedAt"),
                codeFingerprint = obj.requiredString("codeFingerprint").take(128),
                entries = entries,
            )
        }

        val recordLines = root.arrayOrEmpty("recordLines").map { item ->
            val obj = item.asObj()
            val tripId = obj.requiredSafeId("tripId")
            require(tripById.containsKey(tripId)) { "Record line references unknown trip $tripId." }
            RecordLine(
                id = obj.requiredString("id").take(160),
                tripId = tripId,
                at = obj.requiredLong("at"),
                kind = obj.requiredString("kind").take(64),
                reason = obj.string("reason").orEmpty().take(500),
                captureId = obj.string("captureId")?.take(128),
            )
        }

        return DecodedDataArchive(
            snapshot = StoreSnapshot(
                settings = settings,
                trips = trips,
                days = days,
                captures = captures,
                rates = rates,
                travellers = travellers,
                recordLines = recordLines,
            ),
            photoEntries = photoEntries,
            photos = emptyMap(),
        )
    }

    private fun parseSettings(obj: JsonObj?): Settings {
        if (obj == null) return Settings()
        val home = obj.string("homeCurrency")?.let(CurrencyCode::parseOrNull) ?: CurrencyCode.of("INR")
        val base = obj.string("baseCurrency")?.let(CurrencyCode::parseOrNull) ?: home
        val theme = obj.string("theme")?.let { raw -> Settings.Theme.entries.firstOrNull { it.name == raw } }
            ?: Settings.Theme.LIGHT
        val ocr = obj.string("ocrProvider")?.let { raw -> Settings.OcrProvider.entries.firstOrNull { it.name == raw } }
            ?: Settings.OcrProvider.ON_DEVICE
        val reminderObj = obj.objOrNull("reminder")
        val reminder = Reminder(
            enabled = reminderObj?.boolOrDefault("enabled", false) ?: false,
            hour = (reminderObj?.longOrNull("hour") ?: 20L).toInt(),
            minute = (reminderObj?.longOrNull("minute") ?: 30L).toInt(),
        ).normalised()
        val language = obj.string("appLanguage").orEmpty().let { tag ->
            if (tag.isEmpty() || SetupLanguage.of(tag) != null) tag else ""
        }
        val confirmed = obj.boolOrDefault("preferencesConfirmed", false)
        return Settings(
            appLanguage = language,
            preferencesConfirmed = confirmed,
            introCompleted = confirmed && obj.boolOrDefault("introCompleted", false),
            baseCurrency = base,
            homeCurrency = home,
            theme = theme,
            ocrProvider = ocr,
            displayName = obj.string("displayName").orEmpty().take(40),
            reminder = reminder,
            reminderAsked = obj.boolOrDefault("reminderAsked", false),
        )
    }

    private fun requireSafeArchiveEntryName(name: String) {
        require(name.isNotBlank() && !name.startsWith('/') && !name.contains('\\') && !name.contains('\u0000')) {
            "Unsafe path in archive: $name"
        }
        val parts = name.split('/')
        require(parts.all { it.isNotEmpty() && it != "." && it != ".." }) {
            "Path traversal entry refused in archive: $name"
        }
    }

    private fun findEndOfCentralDirectory(bytes: ByteArray): Int? {
        val minOffset = (bytes.size - 22 - 65_535).coerceAtLeast(0)
        for (i in bytes.size - 22 downTo minOffset) {
            if (read32(bytes, i) == 0x06054b50L) {
                val commentLen = read16(bytes, i + 20)
                if (i + 22 + commentLen == bytes.size) return i
            }
        }
        return null
    }

    private fun read16(bytes: ByteArray, offset: Int): Int =
        (bytes[offset].toInt() and 0xFF) or ((bytes[offset + 1].toInt() and 0xFF) shl 8)

    private fun read32(bytes: ByteArray, offset: Int): Long =
        (read16(bytes, offset).toLong() and 0xFFFFL) or ((read16(bytes, offset + 2).toLong() and 0xFFFFL) shl 16)

    private fun crc32(bytes: ByteArray): Long {
        var crc = 0xFFFF_FFFFL
        bytes.forEach { byte ->
            crc = crc xor (byte.toLong() and 0xFF)
            repeat(8) {
                crc = if ((crc and 1L) != 0L) (crc ushr 1) xor 0xEDB8_8320L else crc ushr 1
            }
        }
        return crc xor 0xFFFF_FFFFL
    }
}

private sealed interface JsonVal {
    fun asObj(): JsonObj = this as? JsonObj ?: throw IllegalArgumentException("Expected JSON object.")
    fun asStringOrNull(): String? = (this as? JsonStr)?.value
}

private data class JsonObj(val fields: Map<String, JsonVal>) : JsonVal {
    fun string(key: String): String? = when (val v = fields[key]) {
        null, JsonNull -> null
        is JsonStr -> v.value
        else -> throw IllegalArgumentException("Field '$key' must be a string.")
    }

    fun requiredString(key: String): String =
        string(key) ?: throw IllegalArgumentException("Missing required string '$key'.")

    fun requiredSafeId(key: String): String =
        requiredString(key).also(PhotoPaths::requireSafeId)

    fun longOrNull(key: String): Long? = when (val v = fields[key]) {
        null, JsonNull -> null
        is JsonNum -> v.raw.toLongOrNull() ?: throw IllegalArgumentException("Field '$key' is not an integer.")
        else -> throw IllegalArgumentException("Field '$key' must be a number.")
    }

    fun requiredLong(key: String): Long =
        longOrNull(key) ?: throw IllegalArgumentException("Missing required number '$key'.")

    fun doubleOrNull(key: String): Double? = when (val v = fields[key]) {
        null, JsonNull -> null
        is JsonNum -> v.raw.toDoubleOrNull()?.takeIf { it.isFinite() }
            ?: throw IllegalArgumentException("Field '$key' is not a finite number.")
        else -> throw IllegalArgumentException("Field '$key' must be a number.")
    }

    fun boolOrNull(key: String): Boolean? = when (val v = fields[key]) {
        null, JsonNull -> null
        is JsonBool -> v.value
        else -> throw IllegalArgumentException("Field '$key' must be a boolean.")
    }

    fun boolOrDefault(key: String, default: Boolean): Boolean = boolOrNull(key) ?: default

    fun objOrNull(key: String): JsonObj? = when (val v = fields[key]) {
        null, JsonNull -> null
        is JsonObj -> v
        else -> throw IllegalArgumentException("Field '$key' must be an object.")
    }

    fun arrayOrEmpty(key: String): List<JsonVal> = when (val v = fields[key]) {
        null, JsonNull -> emptyList()
        is JsonArr -> v.items
        else -> throw IllegalArgumentException("Field '$key' must be an array.")
    }
}

private data class JsonArr(val items: List<JsonVal>) : JsonVal
private data class JsonStr(val value: String) : JsonVal
private data class JsonNum(val raw: String) : JsonVal
private data class JsonBool(val value: Boolean) : JsonVal
private data object JsonNull : JsonVal

private class JsonReader(private val input: String) {
    private var index = 0
    private var depth = 0

    fun readRootObject(): JsonObj {
        skipWhitespace()
        val value = readValue()
        skipWhitespace()
        require(index == input.length) { "Unexpected trailing content in JSON manifest." }
        return value.asObj()
    }

    private fun readValue(): JsonVal {
        skipWhitespace()
        require(index < input.length) { "Unexpected end of JSON manifest." }
        return when (input[index]) {
            '{' -> readObject()
            '[' -> readArray()
            '"' -> JsonStr(readString())
            't' -> { expectLiteral("true"); JsonBool(true) }
            'f' -> { expectLiteral("false"); JsonBool(false) }
            'n' -> { expectLiteral("null"); JsonNull }
            '-', in '0'..'9' -> readNumber()
            else -> throw IllegalArgumentException("Unexpected JSON token at $index.")
        }
    }

    private fun readObject(): JsonObj {
        enter()
        try {
            index++ // '{'
            skipWhitespace()
            if (peek('}')) {
                index++
                return JsonObj(emptyMap())
            }
            val map = LinkedHashMap<String, JsonVal>()
            while (true) {
                skipWhitespace()
                require(peek('"')) { "Expected JSON object key at $index." }
                val key = readString()
                skipWhitespace()
                require(peek(':')) { "Expected ':' after key '$key'." }
                index++
                val value = readValue()
                map[key] = value
                skipWhitespace()
                when {
                    peek(',') -> index++
                    peek('}') -> {
                        index++
                        return JsonObj(map)
                    }
                    else -> throw IllegalArgumentException("Expected ',' or '}' in JSON object.")
                }
            }
        } finally {
            depth--
        }
    }

    private fun readArray(): JsonArr {
        enter()
        try {
            index++ // '['
            skipWhitespace()
            if (peek(']')) {
                index++
                return JsonArr(emptyList())
            }
            val list = ArrayList<JsonVal>()
            while (true) {
                list.add(readValue())
                skipWhitespace()
                when {
                    peek(',') -> index++
                    peek(']') -> {
                        index++
                        return JsonArr(list)
                    }
                    else -> throw IllegalArgumentException("Expected ',' or ']' in JSON array.")
                }
            }
        } finally {
            depth--
        }
    }

    private fun readString(): String {
        require(peek('"')) { "Expected '\"' at $index." }
        index++
        val out = StringBuilder()
        while (index < input.length) {
            val c = input[index++]
            when (c) {
                '"' -> return out.toString()
                '\\' -> {
                    require(index < input.length) { "Unterminated escape in JSON string." }
                    when (val esc = input[index++]) {
                        '"', '\\', '/' -> out.append(esc)
                        'b' -> out.append('\b')
                        'f' -> out.append('\u000C')
                        'n' -> out.append('\n')
                        'r' -> out.append('\r')
                        't' -> out.append('\t')
                        'u' -> {
                            require(index + 4 <= input.length) { "Truncated unicode escape in JSON string." }
                            val hex = input.substring(index, index + 4)
                            val code = hex.toIntOrNull(16)
                                ?: throw IllegalArgumentException("Invalid unicode escape \\u$hex.")
                            index += 4
                            out.append(code.toChar())
                        }
                        else -> throw IllegalArgumentException("Invalid JSON escape \\$esc.")
                    }
                }
                else -> {
                    require(c.code >= 0x20) { "Unescaped control character in JSON string." }
                    out.append(c)
                }
            }
        }
        throw IllegalArgumentException("Unterminated JSON string.")
    }

    private fun readNumber(): JsonNum {
        val start = index
        if (peek('-')) index++
        require(index < input.length && input[index].isDigit()) { "Malformed JSON number." }
        while (index < input.length && input[index].isDigit()) index++
        if (index < input.length && input[index] == '.') {
            index++
            require(index < input.length && input[index].isDigit()) { "Malformed JSON fraction." }
            while (index < input.length && input[index].isDigit()) index++
        }
        if (index < input.length && (input[index] == 'e' || input[index] == 'E')) {
            index++
            if (index < input.length && (input[index] == '+' || input[index] == '-')) index++
            require(index < input.length && input[index].isDigit()) { "Malformed JSON exponent." }
            while (index < input.length && input[index].isDigit()) index++
        }
        return JsonNum(input.substring(start, index))
    }

    private fun expectLiteral(literal: String) {
        require(input.startsWith(literal, index)) { "Expected '$literal' at $index." }
        index += literal.length
    }

    private fun skipWhitespace() {
        while (index < input.length && input[index] in " \t\r\n") index++
    }

    private fun peek(ch: Char): Boolean = index < input.length && input[index] == ch

    private fun enter() {
        depth++
        require(depth <= 32) { "JSON nesting exceeds safety limit." }
    }
}
