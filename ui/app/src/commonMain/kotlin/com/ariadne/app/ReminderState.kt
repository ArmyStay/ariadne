package com.ariadne.app

import com.ariadne.core.time.Clock
import com.ariadne.model.LocalDay
import com.ariadne.model.Reminder
import com.ariadne.model.Settings
import com.ariadne.store.Store
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/** Owns reminder delivery and the once-a-day in-app reminder state. */
internal class ReminderState(
    private val state: MutableStateFlow<AppUiState>,
    private val readSettings: () -> Settings,
    private val writeSettings: (Settings) -> Unit,
    private val store: Store,
    private val reminders: Reminders?,
    private val clock: Clock,
    private val scope: CoroutineScope,
    private val report: (Throwable) -> Unit,
    private val say: (String, String?, NoticeKind, Long) -> Unit,
) {
    private var systemReminderArmed = false
    private var remindedOn: LocalDay? = null
    private var reminderLoopStarted = false

    fun openReminderSheet() {
        state.value = state.value.copy(
            reminderSheetOpen = true,
            reminderIsOffer = false,
            reminderNote = currentReminderNote(),
        )
    }

    fun offerReminderOnce() {
        val current = state.value
        if (current.reminderAsked || current.reminder.enabled) return
        if (current.trip == null || current.trip.isClosed) return
        state.value = current.copy(
            reminderSheetOpen = true,
            reminderIsOffer = true,
            reminderNote = currentReminderNote(),
        )
    }

    fun closeReminderSheet() {
        state.value = state.value.copy(
            reminderSheetOpen = false,
            reminderIsOffer = false,
            reminderNote = currentReminderNote(),
        )
        markReminderAsked()
    }

    fun setReminderHour(hour: Int) {
        val reminder = state.value.reminder.atHour(hour)
        state.value = state.value.copy(reminder = reminder)
        if (reminder.enabled) {
            persistReminder(reminder, asked = true)
            armSystemReminder(reminder)
            state.value = state.value.copy(reminderNote = currentReminderNote())
        }
    }

    fun enableReminder() {
        val reminder = state.value.reminder.copy(enabled = true)
        state.value = state.value.copy(
            reminder = reminder,
            reminderSheetOpen = false,
            reminderIsOffer = false,
        )
        persistReminder(reminder, asked = true)
        val platform = reminders
        when {
            platform == null || !platform.available -> {
                state.value = state.value.copy(reminderNote = currentReminderNote())
            }
            platform.permitted -> {
                armSystemReminder(reminder)
                state.value = state.value.copy(reminderNote = currentReminderNote())
            }
            else -> platform.request { granted ->
                if (granted) armSystemReminder(reminder)
                state.value = state.value.copy(reminderNote = currentReminderNote())
            }
        }
        say("A reminder at ${reminder.clock}, every evening.", null, NoticeKind.UNDO, 9_000)
    }

    fun disableReminder() {
        val reminder = state.value.reminder.copy(enabled = false)
        state.value = state.value.copy(
            reminder = reminder,
            reminderSheetOpen = false,
            reminderIsOffer = false,
            reminderNote = currentReminderNote(),
        )
        reminders?.cancel()
        systemReminderArmed = false
        persistReminder(reminder, asked = true)
        say("The evening reminder is off.", null, NoticeKind.UNDO, 9_000)
    }

    private fun markReminderAsked() {
        if (state.value.reminderAsked) return
        persistReminder(state.value.reminder, asked = true)
    }

    private fun persistReminder(reminder: Reminder, asked: Boolean) {
        val settings = readSettings()
        val updated = settings.copy(reminder = reminder, reminderAsked = asked || settings.reminderAsked)
        writeSettings(updated)
        state.value = state.value.copy(
            reminder = updated.reminder,
            reminderAsked = updated.reminderAsked,
        )
        scope.launch {
            runCatching { store.saveSettings(updated) }.onFailure(report)
        }
    }

    fun armSystemReminder(reminder: Reminder) {
        val platform = reminders
        systemReminderArmed = if (platform != null && platform.available && platform.permitted) {
            runCatching { platform.schedule(reminder.hour, reminder.minute) }.getOrDefault(false)
        } else {
            false
        }
    }

    fun currentReminderNote(): String? {
        val reminder = state.value.reminder
        if (!reminder.enabled) return null
        val platform = reminders
        if (platform == null || !platform.available) {
            return "This build cannot notify you while it is closed. The reminder appears " +
                "inside the app at ${reminder.clock}, when it is open."
        }
        if (!platform.permitted) {
            return "Notifications are not allowed for Ariadne on this device, so the reminder " +
                "will appear inside the app at ${reminder.clock} instead."
        }
        if (!systemReminderArmed) {
            return "This build cannot wake on its own while it is closed. The reminder appears " +
                "inside the app at ${reminder.clock}, when it is open."
        }
        return null
    }

    fun refreshCalendar() {
        val day = clock.today()
        if (state.value.calendarToday != day) state.value = state.value.copy(calendarToday = day)
    }

    fun startReminderLoop() {
        if (reminderLoopStarted) return
        reminderLoopStarted = true
        scope.launch {
            while (true) {
                kotlinx.coroutines.delay(30_000)
                runCatching { refreshCalendar(); tickReminder() }.onFailure(report)
            }
        }
    }

    private fun tickReminder() {
        val current = state.value
        val reminder = current.reminder
        if (!reminder.enabled) return
        if (current.trip == null || current.trip.isClosed) return
        val today = clock.today()
        if (today < current.trip.startDate) return
        val now = clock.nowMillis()
        if (!reminder.isDueAt(clock.hourOf(now), clock.minuteOf(now))) return
        if (remindedOn == today) return
        remindedOn = today

        val waiting = current.tripPending.size
        val text = when (waiting) {
            0 -> "It's ${reminder.clock}. Everything is settled — nothing is waiting."
            1 -> "It's ${reminder.clock}. One photograph is still waiting for its figure."
            else -> "It's ${reminder.clock}. $waiting photographs are waiting for their figures."
        }
        val actionable = waiting > 0
        if (!systemReminderArmed) {
            say(text, if (actionable) "close day" else null, NoticeKind.CLOSE_DAY, 20_000)
        }
        reminders?.notifyNow("Ariadne — close day", text)
    }
}
