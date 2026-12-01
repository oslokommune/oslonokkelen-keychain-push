package com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.push

import com.github.oslokommune.oslonokkelen.kpc.model.cli.cli.CliException
import com.github.oslokommune.oslonokkelen.push.PermissionList
import com.github.oslokommune.oslonokkelen.push.TimeInterval
import com.github.oslokommune.oslonokkelen.push.v3.PushList
import kotlinx.serialization.Serializable
import java.net.URI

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
}
