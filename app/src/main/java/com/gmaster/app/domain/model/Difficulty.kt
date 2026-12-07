package com.gmaster.app.domain.model

/** The sixteen selectable opponent strengths. Calibration is Phase 3/14 work. */
enum class Difficulty(val elo: Int) {
    HUNDRED(100),
    TWO_HUNDRED(200),
    THREE_HUNDRED(300),
    FOUR_HUNDRED(400),
    FIVE_HUNDRED(500),
    SIX_HUNDRED(600),
    SEVEN_HUNDRED(700),
    EIGHT_HUNDRED(800),
    NINE_HUNDRED(900),
    ONE_THOUSAND(1000),
    THIRTEEN_HUNDRED(1300),
    FIFTEEN_HUNDRED(1500),
    SEVENTEEN_HUNDRED(1700),
    TWO_THOUSAND(2000),
    TWENTY_FOUR_HUNDRED(2400),
    TWENTY_SEVEN_HUNDRED(2700);

    val label: String get() = "$elo Elo"
}
