package com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.edit

import com.github.oslokommune.oslonokkelen.push.v3.PhoneNumber
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

internal class PhoneNumberInputTest {

    @ParameterizedTest
    @ValueSource(strings = ["12345678", " 123 45 678 ", "123-45-678", "+47 12345678", "+4712345678", "0047 12345678", "+47 123 45 678"])
    fun `A number without another country code is Norwegian`(input: String) {
        assertThat(PhoneNumberInput.parse(input)).isEqualTo(PhoneNumber(countryCode = "47", number = "12345678"))
    }

    @ParameterizedTest
    @ValueSource(strings = ["+46 701234567", "0046 701234567", "+46-70-123 45 67"])
    fun `A country code apart from the number is used`(input: String) {
        assertThat(PhoneNumberInput.parse(input)).isEqualTo(PhoneNumber(countryCode = "46", number = "701234567"))
    }

    @ParameterizedTest
    @ValueSource(strings = ["+46701234567"])
    fun `Another country code must be apart from the number`(input: String) {
        assertThatThrownBy { PhoneNumberInput.parse(input) }
            .isInstanceOf(EditException::class.java)
            .hasMessageContaining("apart")
    }

    @ParameterizedTest
    @ValueSource(strings = ["", "kari", "1234abcd", "+47"])
    fun `Something else isn't a phone number`(input: String) {
        assertThatThrownBy { PhoneNumberInput.parse(input) }.isInstanceOf(EditException::class.java)
    }
}
