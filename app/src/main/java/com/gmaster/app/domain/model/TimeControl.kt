package com.gmaster.app.domain.model

/** Supported game clocks. The countdown implementation arrives in Phase 2. */
enum class TimeControl(
    val label: String,
    val initialMillis: Long,
) {
    ONE_MINUTE("1 min", 60_000L),
    TEN_MINUTES("10 min", 600_000L),
    THIRTY_MINUTES("30 min", 1_800_000L),
    ONE_HOUR("1 hour", 3_600_000L),
    UNLIMITED("Unlimited", 0L);

    val isUnlimited: Boolean get() = this == UNLIMITED
}
