package com.nishan.shubhampowerconnect

/** True when the input is exactly 10 digits, the format used for phone numbers in the app. */
fun isValidPhoneNumber(input: String): Boolean {
    val trimmed = input.trim()
    return trimmed.length == 10 && trimmed.all { it in '0'..'9' }
}

/**
 * Normalizes common Nepali input formats to E.164. 98XXXXXXXX and 098XXXXXXXX both
 * become +97798XXXXXXXX; numbers already carrying a country code are kept.
 * Returns null when the input cannot be a usable phone number.
 */
fun normalizePhoneNumber(input: String): String? {
    val trimmed = input.trim()
    if (trimmed.isEmpty()) return null

    val digits = trimmed.filter { it in '0'..'9' }
    if (digits.isEmpty()) return null

    return when {
        trimmed.startsWith("+") ->
            if (digits.startsWith("977") && digits.length == 13) "+$digits" else null
        digits.startsWith("977") && digits.length == 13 -> "+$digits"
        digits.length == 10 && digits.startsWith("9") -> "+977$digits"
        digits.length == 11 && digits.startsWith("09") -> "+977${digits.substring(1)}"
        else -> null
    }
}

/**
 * A password needs at least 8 characters, one capital letter, one number and
 * one symbol (any character that is not a letter, number or space).
 */
fun isValidPassword(value: String): Boolean {
    if (value.length < 8) return false
    val hasCapital = value.any { it in 'A'..'Z' }
    val hasNumber = value.any { it in '0'..'9' }
    val hasSymbol = value.any { !it.isLetterOrDigit() && !it.isWhitespace() }
    return hasCapital && hasNumber && hasSymbol
}

const val PASSWORD_RULE_MESSAGE =
    "Password must be at least 8 characters and have one number, one capital letter and one symbol."
