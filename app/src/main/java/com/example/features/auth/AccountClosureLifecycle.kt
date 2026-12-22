package com.example.features.auth

enum class ClosedAccountStatus {
    WITHIN_GRACE_PERIOD,
    EXPIRED
}

data class ClosedAccountEvaluation(
    val status: ClosedAccountStatus,
    val remainingDays: Int,
    val remainingHours: Long,
    val closedAtMs: Long?,
    val deadlineMs: Long?
)

object AccountClosureLifecycle {
    const val GRACE_PERIOD_DAYS = 30
    const val DAY_MS = 24L * 60L * 60L * 1000L
    const val GRACE_PERIOD_MS = GRACE_PERIOD_DAYS * DAY_MS

    fun computeScheduledDeletionMs(closedAtMs: Long): Long =
        closedAtMs + GRACE_PERIOD_MS

    fun evaluate(
        closedAtMs: Long?,
        scheduledDeletionAtMs: Long?,
        nowMs: Long = System.currentTimeMillis()
    ): ClosedAccountEvaluation {
        val effectiveDeadlineMs = scheduledDeletionAtMs
            ?: closedAtMs?.let { it + GRACE_PERIOD_MS }
        if (effectiveDeadlineMs == null) {
            return ClosedAccountEvaluation(
                status = ClosedAccountStatus.WITHIN_GRACE_PERIOD,
                remainingDays = GRACE_PERIOD_DAYS,
                remainingHours = GRACE_PERIOD_DAYS * 24L,
                closedAtMs = closedAtMs,
                deadlineMs = null
            )
        }
        val remainingMs = effectiveDeadlineMs - nowMs
        return if (remainingMs <= 0L) {
            ClosedAccountEvaluation(
                status = ClosedAccountStatus.EXPIRED,
                remainingDays = 0,
                remainingHours = 0L,
                closedAtMs = closedAtMs,
                deadlineMs = effectiveDeadlineMs
            )
        } else {
            val days = ((remainingMs + DAY_MS - 1L) / DAY_MS).toInt().coerceAtLeast(1)
            val hours = (remainingMs / 3_600_000L).coerceAtLeast(1L)
            ClosedAccountEvaluation(
                status = ClosedAccountStatus.WITHIN_GRACE_PERIOD,
                remainingDays = days,
                remainingHours = hours,
                closedAtMs = closedAtMs,
                deadlineMs = effectiveDeadlineMs
            )
        }
    }
}
