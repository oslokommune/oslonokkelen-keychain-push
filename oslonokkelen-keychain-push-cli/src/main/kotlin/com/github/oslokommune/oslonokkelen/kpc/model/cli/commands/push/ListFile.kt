package com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.push

import com.charleskorn.kaml.SingleLineStringStyle
import com.charleskorn.kaml.Yaml
import com.charleskorn.kaml.YamlConfiguration
import com.github.oslokommune.oslonokkelen.kpc.model.cli.cli.CliException
import com.github.oslokommune.oslonokkelen.push.PermissionList
import com.github.oslokommune.oslonokkelen.push.TimeInterval
import com.github.oslokommune.oslonokkelen.push.v3.PushList
import com.github.oslokommune.oslonokkelen.push.v3.PushListState
import kotlinx.serialization.Serializable
import java.net.URI
import java.nio.file.Files
import java.nio.file.Path

/**
 * A list as it is written in the yaml file `push` reads: the body of `PUT /lists/{listId}` in push API v3, with the
 * list's id added. The same file can be pushed with v2 and with v3.
 */
@Serializable
data class ListFile(
    val id: String,
    val title: String,
    val description: String? = null,
    val links: List<PushList.Link> = emptyList(),
    val rules: List<PushList.Rule>,
    val members: List<PushList.Member>
) {

    fun toV3(): PushList {
        return PushList(
            title = title,
            description = description,
            links = links,
            rules = rules,
            members = members
        )
    }

    /**
     * Rules with the same `from` and `until` are one v2 permission with several assets, and a member who may invite
     * guests is a recipient who can share. v2 has room for one link.
     */
    fun toV2(): PermissionList {
        val file = this

        if (links.size > 1) {
            throw CliException("Push API v2 takes at most one link, and the list $id has ${links.size}")
        }

        return PermissionList.build(id, title) {
            for (member in file.members) {
                addRecipientByPhoneNumber(member.phoneNumber.countryCode, member.phoneNumber.number, member.canInviteGuests)
            }
            for ((interval, rules) in file.rules.groupBy { rule -> TimeInterval(start = rule.from, end = rule.until) }) {
                addPermission(interval = interval, assetIds = rules.map { rule -> rule.asset })
            }
            for (link in file.links) {
                externalLink(link.title, URI.create(link.url))
            }
            if (file.description != null) {
                additionalInformation(file.description)
            }
        }
    }

    /**
     * The file as yaml, without the fields that are left at their defaults.
     */
    fun toYaml(): String {
        return writer.encodeToString(serializer(), this) + "\n"
    }

    fun write(path: Path) {
        try {
            path.toAbsolutePath().parent?.let { folder -> Files.createDirectories(folder) }
            Files.writeString(path, toYaml(), Charsets.UTF_8)
        } catch (ex: Exception) {
            throw CliException("Failed to write the list to $path: ${ex.message}", ex)
        }
    }

    companion object {

        // Strings are quoted only where yaml would read them as something else, like a country code as a number
        private val writer = Yaml(
            configuration = YamlConfiguration(
                encodeDefaults = false,
                singleLineStringStyle = SingleLineStringStyle.PlainExceptAmbiguous
            )
        )

        fun read(path: Path): ListFile {
            return try {
                Yaml.default.decodeFromString(serializer(), Files.readString(path, Charsets.UTF_8))
            } catch (ex: Exception) {
                throw CliException("Failed to read the list from $path: ${ex.message}", ex)
            }
        }

        /**
         * What was pushed to the list, as a file that pushes it again.
         */
        fun from(state: PushListState): ListFile {
            return ListFile(
                id = state.id,
                title = state.title,
                description = state.description,
                links = state.links,
                rules = state.rules,
                members = state.members.map { member -> PushList.Member(phoneNumber = member.phoneNumber, canInviteGuests = member.canInviteGuests) }
            )
        }
    }
}
