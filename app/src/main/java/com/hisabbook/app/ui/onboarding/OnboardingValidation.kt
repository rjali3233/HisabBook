package com.hisabbook.app.ui.onboarding

/** Pure functions so they can be unit tested without Android. */
object OnboardingValidation {
    const val MAX_NAME_LENGTH = 60
    private val phoneRegex = Regex("^\\+?\\d{7,15}$")

    fun cleanName(raw: String): String = raw.trim().replace(Regex("\\s+"), " ")

    fun isValidName(raw: String): Boolean {
        val n = cleanName(raw)
        return n.isNotEmpty() && n.length <= MAX_NAME_LENGTH
    }

    /** Keeps a leading-style "+" and digits; converts Urdu/Arabic-Indic digits to ASCII. Drops spaces and dashes. */
    fun normalizePhone(raw: String): String = buildString {
        raw.forEach { ch ->
            when {
                ch == '+' -> append('+')
                Character.isDigit(ch) -> append(Character.forDigit(Character.digit(ch, 10), 10))
            }
        }
    }

    /** Phone is optional: blank is valid. */
    fun isValidPhone(raw: String): Boolean =
        raw.isBlank() || phoneRegex.matches(normalizePhone(raw))
}
