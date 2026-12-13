package com.otpautofillpro.app.data

object OtpExtractor {
    private val otpKeywords = listOf(
        "otp", "kode", "verifikasi", "verification", "code", "pin",
        "masuk", "login", "auth", "authentication", "security", "keamanan",
        "passcode", "one-time", "one time", "whatsapp", "wa", "sms"
    )

    private val prefixedCodePattern = Regex("""\b[A-Za-z]{1,3}[-\s]?(\d{4,8})\b""")
    private val plainCodePattern = Regex("""(?<![A-Za-z0-9.])\b(\d{4,8})\b(?![A-Za-z0-9.])""")
    private val phoneCandidatePattern = Regex("""\+?\d[\d\s\-()]{7,16}\d""")

    fun normalizePhone(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        if (digits.isEmpty()) return ""
        return when {
            digits.startsWith("0") && digits.length >= 9 -> "62" + digits.drop(1)
            else -> digits
        }
    }

    fun isSamePhone(a: String, b: String): Boolean {
        val na = normalizePhone(a)
        val nb = normalizePhone(b)
        if (na.isBlank() || nb.isBlank()) return false
        if (na == nb) return true
        val tailA = na.takeLast(9)
        val tailB = nb.takeLast(9)
        return tailA.length >= 9 && tailA == tailB
    }

    fun extractPhoneNumber(text: String): String? {
        if (text.isBlank()) return null
        return phoneCandidatePattern.findAll(text)
            .map { normalizePhone(it.value) }
            .firstOrNull { it.length in 9..16 }
    }

    fun extractBestOtp(text: String): String? {
        if (text.isBlank()) return null
        val lower = text.lowercase()
        val hasContext = otpKeywords.any { lower.contains(it) }

        val prefixed = prefixedCodePattern.findAll(text)
            .mapNotNull { match ->
                val code = match.groupValues[1]
                val prefix = match.value.takeWhile { it.isLetter() }.lowercase()
                if (prefix in setOf("wa", "id", "no", "pin", "v", "c", "g") || hasContext || code.length == 6) code else null
            }
            .toList()

        if (prefixed.isNotEmpty()) {
            return prefixed.firstOrNull { it.length == 6 } ?: prefixed.first()
        }

        val candidates = plainCodePattern.findAll(text)
            .map { it.groupValues[1] }
            .filter { candidate ->
                val asInt = candidate.toIntOrNull() ?: return@filter false
                val looksLikeYear = candidate.length == 4 && asInt in 2020..2035
                hasContext || !looksLikeYear
            }
            .toList()

        if (candidates.isEmpty()) return null

        return candidates.firstOrNull { it.length == 6 }
            ?: candidates.firstOrNull { it.length == 4 }
            ?: candidates.first()
    }
}
