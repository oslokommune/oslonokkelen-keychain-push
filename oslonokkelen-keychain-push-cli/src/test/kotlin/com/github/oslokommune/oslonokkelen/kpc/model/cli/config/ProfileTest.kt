package com.github.oslokommune.oslonokkelen.kpc.model.cli.config

import com.github.oslokommune.oslonokkelen.kpc.model.cli.cli.CliException
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

internal class ProfileTest {

    @Test
    fun `A profile with only an api secret uses push API v2`() {
        val profile = profile(apiSecret = "don't-tell-anyone", clientId = null, clientSecret = null)

        assertThat(profile.resolveApiVersion(requested = null)).isEqualTo(Configuration.ApiVersion.V2)
    }

    @Test
    fun `A profile with an API client uses push API v3 unless v2 is asked for`() {
        val profile = profile(apiSecret = "don't-tell-anyone", clientId = "booking-client", clientSecret = "don't-tell-anyone-either")

        assertThat(profile.resolveApiVersion(requested = null)).isEqualTo(Configuration.ApiVersion.V3)
        assertThat(profile.resolveApiVersion(requested = Configuration.ApiVersion.V2)).isEqualTo(Configuration.ApiVersion.V2)
    }

    @Test
    fun `Asking for push API v3 with a profile without an API client says how to add one`() {
        val profile = profile(apiSecret = "don't-tell-anyone", clientId = null, clientSecret = null)

        val ex = assertThrows<CliException> { profile.resolveApiVersion(requested = Configuration.ApiVersion.V3) }

        assertThat(ex).hasMessage(
            "The profile test-system@https://backend.example.com has no API client for push API v3. Add one with `keychain-pusher config set-api-client`."
        )
    }

    private fun profile(apiSecret: String?, clientId: String?, clientSecret: String?): Configuration.Profile {
        return Configuration.Profile(
            systemId = "test-system",
            apiSecret = apiSecret,
            backendUri = "https://backend.example.com",
            grpcUri = "https://backend.example.com",
            clientId = clientId,
            clientSecret = clientSecret
        )
    }
}
