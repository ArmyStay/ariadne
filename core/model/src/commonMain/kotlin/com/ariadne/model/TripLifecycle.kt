package com.ariadne.model

public enum class TripPhase { ACTIVE, CLOSING, CLOSED }
public enum class TripEvent { BEGIN_CLOSE, FINISH_SETTLED, FINISH_UNSETTLED, CANCEL_CLOSE, REOPEN }
public sealed interface TripTransition {
    public data class Accepted(public val phase: TripPhase) : TripTransition
    public data class Refused(public val reason: String) : TripTransition
}

/** Total lifecycle rule. Reopening returns to Active but is always an audited event. */
public object TripLifecycle {
    public fun next(phase: TripPhase, event: TripEvent, start: LocalDay?, outstanding: Int, reason: String? = null): TripTransition {
        if (start == null) return TripTransition.Refused("A trip needs a start date before it can close.")
        if (outstanding < 0) return TripTransition.Refused("Invalid outstanding count.")
        val target = when (event) {
            TripEvent.BEGIN_CLOSE -> if (phase == TripPhase.ACTIVE) TripPhase.CLOSING else null
            TripEvent.CANCEL_CLOSE -> if (phase == TripPhase.CLOSING) TripPhase.ACTIVE else null
            TripEvent.FINISH_SETTLED -> if (phase == TripPhase.CLOSING && outstanding == 0) TripPhase.CLOSED else null
            TripEvent.FINISH_UNSETTLED -> if (phase == TripPhase.CLOSING) TripPhase.CLOSED else null
            TripEvent.REOPEN -> if (phase == TripPhase.CLOSED && !reason.isNullOrBlank() && reason.trim().length <= 500) TripPhase.ACTIVE else null
        }
        return target?.let(TripTransition::Accepted) ?: TripTransition.Refused(when {
            event == TripEvent.REOPEN && reason.isNullOrBlank() -> "Give a reason for reopening this trip."
            event == TripEvent.FINISH_SETTLED && outstanding > 0 -> "Settle the outstanding frames or explicitly mark them unsettled."
            else -> "That transition is not allowed from ${phase.name.lowercase()}."
        })
    }
}

public data class RecordLine(public val id: String, public val tripId: String, public val at: Long,
    public val kind: String, public val reason: String, public val captureId: String? = null)

public object DayReconciliation {
    public fun pending(capture: Capture): Boolean = capture.unsettled || !capture.state.isFinished || capture.integrityIssues.isNotEmpty()
    public fun ready(capture: Capture): Boolean = pending(capture) && capture.hasAmount &&
        !capture.markedNoAmount && capture.integrityIssues.isEmpty() && capture.batchEligible &&
        capture.state != CaptureState.QUEUED && capture.state != CaptureState.EXTRACTING
    /** Bind a preview to the exact facts, not merely the id of the frame. */
    public fun key(capture: Capture): String = CaptureIntegrity.reviewKey(capture) + "|${capture.state}|${capture.integrityReview}|${capture.batchEligible}|${capture.unsettled}"
}
