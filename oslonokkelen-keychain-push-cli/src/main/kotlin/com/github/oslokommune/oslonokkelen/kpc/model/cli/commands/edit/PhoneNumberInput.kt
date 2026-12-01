package com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.edit

import com.github.oslokommune.oslonokkelen.push.v3.PhoneNumber

/**
 * Reads a phone number the way people type it: `12345678` and `123 45 678` get [DEFAULT_COUNTRY_CODE], while
 * `+46 701234567` and `0046 701234567` name their own. A country code written together with the number is only
 * recognised when it is the default one (`+4712345678`), since country codes have different lengths.
 */
object PhoneNumberInput {

    const val DEFAULT_COUNTRY_CODE = "47"

    private val separators = Regex("[\\s.()-]")
    private val countryCodeApart = Regex("^(\\d{1,3})[\\s.-]+(.+)$")

    fun parse(input: String, defaultCountryCode: String = DEFAULT_COUNTRY_CODE): PhoneNumber {
        val trimmed = input.trim()
        val international = when {
            trimmed.startsWith("+") -> trimmed.drop(1).trim()
            trimmed.startsWith("00") -> trimmed.drop(2).trim()
            else -> null
        }

        if (international == null) {
            return PhoneNumber(countryCode = defaultCountryCode, number = digits(trimmed, input))
        }

        val apart = countryCodeApart.find(international)
        return when {
            apart != null -> PhoneNumber(countryCode = apart.groupValues[1], number = digits(apart.groupValues[2], input))
            international.startsWith(defaultCountryCode) -> PhoneNumber(countryCode = defaultCountryCode, number = digits(international.drop(defaultCountryCode.length), input))
            else -> throw EditException("Write the country code apart from the number, like +46 701234567")
        }
    }

    private fun digits(number: String, input: String): String {
        val digits = number.replace(separators, "")
        if (digits.isEmpty() || !digits.all { char -> char in '0'..'9' }) {
            throw EditException("'${input.trim()}' isn't a phone number")
        }
        return digits
    }
}
