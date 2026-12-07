package com.gmaster.app.domain.model

/**
 * The five GMaster coaches. Personality never changes chess accuracy; it only changes
 * how facts are communicated. Full profiles and dialogue arrive in Phase 4.
 */
enum class CoachId(
    val displayName: String,
    val tagline: String,
    val accentArgb: Long,
    val initial: String,
) {
    TABEEN(
        displayName = "Tabeen",
        tagline = "Loud. Tactical. Always hungry.",
        accentArgb = 0xFFE07A3F,
        initial = "T",
    ),
    MATTHEW(
        displayName = "Matthew",
        tagline = "Calm, positional, precise.",
        accentArgb = 0xFF4A6FA5,
        initial = "M",
    ),
    MANYFOLDS(
        displayName = "ManyFolds",
        tagline = "Creator. Elite. Direct.",
        accentArgb = 0xFF7A4FA5,
        initial = "MF",
    ),
    RADIT(
        displayName = "Radit",
        tagline = "Small. Fast. Surprising.",
        accentArgb = 0xFF2E9E8F,
        initial = "R",
    ),
    IRA(
        displayName = "Ira",
        tagline = "Few words. Strongest moves.",
        accentArgb = 0xFFC96A8A,
        initial = "I",
    ),
}
