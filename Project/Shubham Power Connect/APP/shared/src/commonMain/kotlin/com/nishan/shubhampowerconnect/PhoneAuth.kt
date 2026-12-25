package com.nishan.shubhampowerconnect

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
            if (digits.length in 8..15) "+$digits" else null
        digits.startsWith("977") && digits.length == 13 -> "+$digits"
        digits.length == 10 && digits.startsWith("9") -> "+977$digits"
        digits.length == 11 && digits.startsWith("09") -> "+977${digits.substring(1)}"
        digits.length in 11..15 -> "+$digits"
        else -> null
    }
}
