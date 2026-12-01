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

    fun addProfile(
        systemId: String,
        apiSecret: String?,
        backendUri: String,
        grpcUri: String,
        clientId: String? = null,
        clientSecret: String? = null
    ) {
        if (configuration.profiles.any { it.systemId == systemId && it.backendUri == backendUri }) {
            throw CliException("Already have profile for system $systemId @ $backendUri")
        }

        val newProfile = Configuration.Profile(
            backendUri = backendUri,
            grpcUri = grpcUri,
            apiSecret = apiSecret,
            systemId = systemId,
            clientId = clientId,
            clientSecret = clientSecret
        )

        mutateConfiguration {
            configuration.copy(
                profiles = configuration.profiles + newProfile,
                activeProfileId = newProfile.id
            )
        }
    }

    /**
     * Gives the profile an API client for push API v3, replacing the one it has.
     */
    fun setApiClient(profileId: String, clientId: String, clientSecret: String) {
        requireProfile(profileId)

        mutateConfiguration {
            configuration.copy(
                profiles = configuration.profiles.map { profile ->
                    if (profile.id == profileId) profile.copy(clientId = clientId, clientSecret = clientSecret) else profile
                }
            )
        }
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
