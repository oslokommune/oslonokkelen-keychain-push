package com.github.oslokommune.oslonokkelen.kpc.model.cli.config

import com.github.oslokommune.oslonokkelen.kpc.model.cli.cli.CliException
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

@Serializable
data class Configuration(
    val activeProfileId: String? = null,
    val profiles: List<Profile> = emptyList()
) {

    /**
     * A system at one backend, with credentials for push API v2, v3 or both.
     *
     * @property apiSecret The system's own key, for v2.
     * @property clientId The API client with the push grant for the system, for v3.
     * @property clientSecret The secret of [clientId].
     */
    @Serializable
    data class Profile(
        val systemId: String,
        val apiSecret: String? = null,
        val backendUri: String,
        val grpcUri: String,
        val clientId: String? = null,
        val clientSecret: String? = null
    ) {

        @Transient
        val id = "$systemId@$backendUri"

        val apiVersions: List<ApiVersion>
            get() = listOfNotNull(
                ApiVersion.V2.takeIf { apiSecret != null },
                ApiVersion.V3.takeIf { clientId != null && clientSecret != null }
            )

        /**
         * The version a command uses: [requested] when it is given, otherwise v3 when the profile has an API client and
         * v2 when it doesn't.
         */
        fun resolveApiVersion(requested: ApiVersion?): ApiVersion {
            val version = requested ?: if (ApiVersion.V3 in apiVersions) ApiVersion.V3 else ApiVersion.V2

            if (version !in apiVersions) {
                throw CliException(
                    when (version) {
                        ApiVersion.V2 -> "The profile $id has no api secret for push API v2. Add one with `keychain-pusher config add-legacy`."
                        ApiVersion.V3 -> "The profile $id has no API client for push API v3. Add one with `keychain-pusher config add`."
                    }
                )
            }

            return version
        }
    }

    enum class ApiVersion(val label: String) {
        V2("v2"),
        V3("v3")
    }

    companion object {

        val default = Configuration()
    }
}
