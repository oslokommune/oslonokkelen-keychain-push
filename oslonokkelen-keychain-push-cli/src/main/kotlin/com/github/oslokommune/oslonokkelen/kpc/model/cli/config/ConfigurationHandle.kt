package com.github.oslokommune.oslonokkelen.kpc.model.cli.config

import com.github.oslokommune.oslonokkelen.kpc.model.cli.cli.CliException
import com.github.oslokommune.oslonokkelen.kpc.model.cli.cli.CompletionLists
import java.nio.file.Path

/**
 * @property completionLists Next to the config file, and kept up to date with its profile ids.
 */
class ConfigurationHandle(
    private var configuration: Configuration,
    private val path: Path
) {

    val completionLists = CompletionLists(path.resolveSibling(CompletionLists.FOLDER_NAME))

    init {
        completionLists.writeProfiles(profileIds)
    }

    val profileIds: Set<String>
        get() = configuration.profiles.map { it.id }.toSet()

    val activeProfileId: String?
        get() = configuration.activeProfileId

    fun removeProfile(profileId: String) {
        mutateConfiguration {
            val filteredProfiles = configuration.profiles.filterNot { it.id == profileId }

            configuration.copy(
                profiles = filteredProfiles,
                activeProfileId = filteredProfiles.firstOrNull()?.id
            )
        }
    }

    /**
     * Gives the system's profile at [backendUri] an api secret for push API v2, creating the profile when there is
     * none and replacing the secret it has. The profile becomes the active one.
     *
     * @return Whether the profile was created.
     */
    fun addApiSecret(
        systemId: String,
        backendUri: String,
        grpcUri: String,
        apiSecret: String
    ): Boolean {
        return addCredentials(
            systemId = systemId,
            backendUri = backendUri,
            grpcUri = grpcUri,
            update = { profile -> profile.copy(apiSecret = apiSecret) }
        )
    }

    /**
     * Gives the system's profile at [backendUri] an API client for push API v3, creating the profile when there is
     * none and replacing the API client it has. The profile becomes the active one.
     *
     * @return Whether the profile was created.
     */
    fun addApiClient(
        systemId: String,
        backendUri: String,
        clientId: String,
        clientSecret: String
    ): Boolean {
        return addCredentials(
            systemId = systemId,
            backendUri = backendUri,
            // Push API v3 has no grpc endpoint
            grpcUri = backendUri,
            update = { profile -> profile.copy(clientId = clientId, clientSecret = clientSecret) }
        )
    }

    private fun addCredentials(
        systemId: String,
        backendUri: String,
        grpcUri: String,
        update: (Configuration.Profile) -> Configuration.Profile
    ): Boolean {
        val existing = configuration.profiles.firstOrNull { it.systemId == systemId && it.backendUri == backendUri }
        val profile = update(existing ?: Configuration.Profile(systemId = systemId, backendUri = backendUri, grpcUri = grpcUri))

        mutateConfiguration {
            configuration.copy(
                profiles = if (existing != null) {
                    configuration.profiles.map { if (it.id == profile.id) profile else it }
                } else {
                    configuration.profiles + profile
                },
                activeProfileId = profile.id
            )
        }

        return existing == null
    }

    fun requireProfile(id: String): Configuration.Profile {
        return configuration.profiles.firstOrNull { it.id == id } ?: throw IllegalStateException("No profile: $id")
    }

    fun useProfile(id: String) {
        if (!profileIds.contains(id)) {
            throw CliException("No profile with id: $id")
        }

        mutateConfiguration {
            configuration.copy(
                activeProfileId = id
            )
        }
    }

    private fun mutateConfiguration(block: () -> Configuration) {
        val updatedConfiguration = block()
        ConfigProvider.write(path, updatedConfiguration)
        configuration = updatedConfiguration
        completionLists.writeProfiles(profileIds)
    }
}
