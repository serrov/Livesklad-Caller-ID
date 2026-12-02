package com.livesklad.callerid.util

import com.google.i18n.phonenumbers.NumberParseException
import com.google.i18n.phonenumbers.PhoneNumberUtil
import com.google.i18n.phonenumbers.Phonenumber

data class NormalizedPhone(
    val raw: String,
    val e164: String?,
    val national: String?,
    val isValid: Boolean,
    val isPossible: Boolean,
    val isHidden: Boolean
)

class PhoneNumberNormalizer(
    private val defaultRegion: String = DEFAULT_REGION
) {

    private val phoneUtil: PhoneNumberUtil = PhoneNumberUtil.getInstance()

    fun normalize(raw: String?): NormalizedPhone {
        val original = raw?.trim().orEmpty()
        val digits = original.filter(Char::isDigit)

        if (original.isBlank() || digits.isEmpty() || original.lowercase() in HIDDEN_VALUES) {
            return NormalizedPhone(
                raw = original,
                e164 = null,
                national = null,
                isValid = false,
                isPossible = false,
                isHidden = true
            )
        }

        val input = normalizeRussianTrunk(original, digits)

        val parsed = try {
            phoneUtil.parse(input, defaultRegion)
        } catch (_: NumberParseException) {
            null
        }

        if (parsed == null) {
            return NormalizedPhone(
                raw = original,
                e164 = null,
                national = null,
                isValid = false,
                isPossible = false,
                isHidden = false
            )
        }

        val isValid = phoneUtil.isValidNumber(parsed)
        val isPossible = phoneUtil.isPossibleNumber(parsed)

        return NormalizedPhone(
            raw = original,
            e164 = if (isValid || isPossible) format(parsed, PhoneNumberUtil.PhoneNumberFormat.E164) else null,
            national = if (isValid || isPossible) format(parsed, PhoneNumberUtil.PhoneNumberFormat.NATIONAL) else null,
            isValid = isValid,
            isPossible = isPossible,
            isHidden = false
        )
    }

    fun toE164OrNull(raw: String?): String? = normalize(raw).e164

    fun sameNumber(first: String?, second: String?): Boolean {
        val a = toE164OrNull(first) ?: return false
        val b = toE164OrNull(second) ?: return false
        return a == b
    }

    private fun normalizeRussianTrunk(input: String, digits: String): String {
        if (defaultRegion != "RU") return input
        if (digits.length == 11 && digits.startsWith("8")) {
            return "+7" + digits.drop(1)
        }
        return input
    }

    private fun format(
        number: Phonenumber.PhoneNumber,
        format: PhoneNumberUtil.PhoneNumberFormat
    ): String? = try {
        phoneUtil.format(number, format)
    } catch (_: Exception) {
        null
    }

    companion object {
        const val DEFAULT_REGION = "RU"

        private val HIDDEN_VALUES = setOf(
            "unknown",
            "private",
            "restricted",
            "anonymous",
            "unavailable",
            "скрыт",
            "скрытый",
            "неизвестен",
            "неизвестный",
            "номер скрыт"
        )
    }
}
