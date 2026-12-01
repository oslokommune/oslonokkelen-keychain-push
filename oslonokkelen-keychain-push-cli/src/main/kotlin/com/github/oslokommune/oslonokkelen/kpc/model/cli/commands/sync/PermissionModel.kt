package com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.sync

import com.github.oslokommune.oslonokkelen.push.PermissionList
import com.github.oslokommune.oslonokkelen.push.TimeInterval
import com.github.oslokommune.oslonokkelen.push.v3.PhoneNumber
import com.github.oslokommune.oslonokkelen.push.v3.PushList
import kotlinx.serialization.Serializable
import java.net.URI

/**
 * A permission as it is written in the yaml file `sync` reads. The same file can be pushed with v2 and with v3.
 */
@Serializable
data class PermissionModel(
    val id: String,
    val title: String,
    val recipients: List<Recipient>,
    val permissions: List<Permission>,
    val information: Information? = null,
    val link: Link? = null
) {

    @Serializable
    data class Recipient(
        val phoneNumber: PhoneNumber,
        val canShare: Boolean? = null
    ) {
        @Serializable
        data class PhoneNumber(
            val countryCode: String,
            val phoneNumber: String
        )
    }

    @Serializable
    data class Information(
        val content: String
    )

    @Serializable
    data class Link(
        val title: String,
        val uri: String
    )

    @Serializable
    data class Permission(
        val assetIds: List<String>,
        val fromDate: String,
        val untilDate: String,
        val fromTime: String,
        val untilTime: String
    ) {

        val interval: TimeInterval
            get() = TimeInterval.parse(fromDate = fromDate, fromTime = fromTime, endDate = untilDate, endTime = untilTime)
    }

    fun toV2(): PermissionList {
        val model = this

        return PermissionList.build(id, title) {
            for (recipient in model.recipients) {
                addRecipientByPhoneNumber(recipient.phoneNumber.countryCode, recipient.phoneNumber.phoneNumber, recipient.canShare ?: false)
            }
            for (permission in model.permissions) {
                addPermission(assetIds = permission.assetIds, interval = permission.interval)
            }
            if (model.link != null) {
                externalLink(model.link.title, URI.create(model.link.uri))
            }
            if (model.information != null) {
                additionalInformation(model.information.content)
            }
        }
    }

    /**
     * A permission with several assets is one rule per asset, and a recipient is a member who may invite guests when
     * they may share.
     */
    fun toV3(): PushList {
        return PushList(
            title = title,
            description = information?.content,
            links = listOfNotNull(link?.let { link -> PushList.Link(title = link.title, url = link.uri) }),
            rules = permissions.flatMap { permission ->
                permission.assetIds.map { asset -> PushList.Rule(asset = asset, from = permission.interval.start, until = permission.interval.end) }
            },
            members = recipients.map { recipient ->
                PushList.Member(
                    phoneNumber = PhoneNumber(countryCode = recipient.phoneNumber.countryCode, number = recipient.phoneNumber.phoneNumber),
                    canInviteGuests = recipient.canShare ?: false
                )
            }
        )
    }
}
