package com.gmaster.app.domain.model

/**
 * The full identity of a coach. [CoachId] stays the lightweight key used across the
 * app; this adds the human-facing profile and the parameters that shape how the coach
 * speaks and which strength it defaults to.
 *
 * Personality never changes chess accuracy. The profile only changes voice, default
 * difficulty and the flavour text shown to the player.
 */
data class CoachProfile(
    val id: CoachId,
    val bio: String,
    val styleSummary: String,
    val defaultDifficulty: Difficulty,
    val voicePitch: Float,
    val voiceRate: Float,
) {
    val displayName: String get() = id.displayName
    val tagline: String get() = id.tagline
    val accentArgb: Long get() = id.accentArgb
    val initial: String get() = id.initial
}

/**
 * Single source of truth for the five polished profiles. Kept separate from [CoachId]
 * so the enum can stay a stable persisted key.
 */
object CoachProfiles {

    fun of(id: CoachId): CoachProfile = when (id) {
        CoachId.TABEEN -> CoachProfile(
            id = id,
            bio = "Loud, tactical and always hunting the next attack. Tabeen treats every " +
                "position like a race to the enemy king and would rather miss a quiet " +
                "pawn than a chance to strike.",
            styleSummary = "Aggressive: open lines, sacrifices and fast attacks.",
            defaultDifficulty = Difficulty.EIGHT_HUNDRED,
            voicePitch = 1.10f,
            voiceRate = 1.05f,
        )

        CoachId.MATTHEW -> CoachProfile(
            id = id,
            bio = "Calm, positional and precise. Matthew would rather improve a knight " +
                "than grab a pawn, and he wins by squeezing small advantages until they " +
                "become decisive.",
            styleSummary = "Positional: build small edges and avoid needless risk.",
            defaultDifficulty = Difficulty.ONE_THOUSAND,
            voicePitch = 0.95f,
            voiceRate = 0.95f,
        )

        CoachId.MANYFOLDS -> CoachProfile(
            id = id,
            bio = "The creator of GMaster. Elite, direct and allergic to excuses, " +
                "ManyFolds plays the objectively strongest move and expects you to do " +
                "the same.",
            styleSummary = "Universal: strongest move, sharp technique, no mercy.",
            defaultDifficulty = Difficulty.TWO_THOUSAND,
            voicePitch = 1.00f,
            voiceRate = 1.00f,
        )

        CoachId.RADIT -> CoachProfile(
            id = id,
            bio = "Small, fast and full of surprises. Radit thrives in messy positions " +
                "and loves traps, gambits and unusual but sound ideas that put opponents " +
                "on the back foot.",
            styleSummary = "Dynamic: traps, gambits and sound tactical surprises.",
            defaultDifficulty = Difficulty.SEVEN_HUNDRED,
            voicePitch = 1.20f,
            voiceRate = 1.15f,
        )

        CoachId.IRA -> CoachProfile(
            id = id,
            bio = "Few words, strongest moves. Ira says only what matters and lets the " +
                "board do the talking.",
            styleSummary = "Precise: minimal commentary, maximum accuracy.",
            defaultDifficulty = Difficulty.TWENTY_FOUR_HUNDRED,
            voicePitch = 0.90f,
            voiceRate = 0.90f,
        )
    }

    val all: List<CoachProfile> = CoachId.entries.map(::of)
}
