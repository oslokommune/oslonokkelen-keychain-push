package com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.show

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.core.Context
import com.github.ajalt.clikt.parameters.arguments.argument
import com.github.oslokommune.oslonokkelen.kpc.model.cli.cli.CliException
import com.github.oslokommune.oslonokkelen.kpc.model.cli.cli.CliOutput
import com.github.oslokommune.oslonokkelen.kpc.model.cli.cli.CliService
import com.github.oslokommune.oslonokkelen.kpc.model.cli.cli.CompletionLists
import com.github.oslokommune.oslonokkelen.kpc.model.cli.cli.apiVersionOption
import com.github.oslokommune.oslonokkelen.kpc.model.cli.config.Configuration
import com.github.oslokommune.oslonokkelen.push.PermissionListId
import com.github.oslokommune.oslonokkelen.push.PermissionState
import com.github.oslokommune.oslonokkelen.push.v3.PushListState

class ShowCommand(
    private val out: CliOutput,
    private val cliService: CliService
) : CliktCommand(
    name = "show"
) {

    private val id by argument("LIST_ID", help = "Id of the list", completionCandidates = CompletionLists.listIds)

    private val api by apiVersionOption()

    override fun help(context: Context): String {
        return "Show a list: what was pushed, its version, and where each member and guest is"
    }

    override fun run() {
        val session = cliService.activeSession(api)

        when (session.apiVersion) {
            Configuration.ApiVersion.V2 -> session.withV2Client { pushClient ->
                out.printV2List(id, pushClient.queryState(PermissionListId(id)))
            }

            Configuration.ApiVersion.V3 -> session.withV3Client { pushClient ->
                out.printList(pushClient.findList(id) ?: throw CliException("The system has no list '$id'"))
            }
        }
    }
}

fun CliOutput.printList(list: PushListState) {
    header("List ${list.id}")
    keyValues {
        add("Version", list.version.toString())
        add("Title", list.title)
        add("Description", list.description ?: "-")
        for (link in list.links) {
            add("Link", "${link.title} (${link.url})")
        }
    }

    table(caption = "Rules") {
        headers("Asset", "From", "Until")
        for (rule in list.rules) {
            row(rule.asset, rule.from.toString(), rule.until.toString())
        }
    }

    table(caption = "Members") {
        headers("Phone number", "Status", "Code", "Guests", "Invited at", "Joined at", "Name")
        for (member in list.members) {
            row(
                member.phoneNumber.toString(),
                member.status.value ?: "unknown",
                member.code ?: "-",
                if (member.canInviteGuests) "May invite" else "-",
                member.invitedAt.toString(),
                member.joinedAt?.toString() ?: "-",
                member.name ?: "-"
            )
        }
    }

    if (list.guests.isNotEmpty()) {
        table(caption = "Guests") {
            headers("Name", "Invited by", "Joined at")
            for (guest in list.guests) {
                row(guest.name, guest.invitedBy.toString(), guest.joinedAt.toString())
            }
        }
    }
}

/**
 * A v2 permission in the words of v3: recipients are members, pending is invited and confirmed is joined. v2 can't
 * return the title, the rules or the guests.
 */
private fun CliOutput.printV2List(id: String, state: PermissionState) {
    header("List $id")
    keyValues {
        add("Version", "${state.version} (push API v2, not comparable with v3)")
        add("Description", state.information?.content ?: "-")
        add("Link", state.link?.let { link -> "${link.title} (${link.uri})" } ?: "-")
    }

    table(caption = "Members") {
        headers("Phone number", "Status", "Code", "Guests", "Invited at", "Joined at", "Name")
        for (recipient in state.pendingRecipients) {
            row(
                "+${recipient.phoneNumber.countryCode} ${recipient.phoneNumber.phoneNumber}",
                "invited",
                recipient.keyCode,
                if (recipient.canShare) "May invite" else "-",
                recipient.pushedAt.toString(),
                "-",
                "-"
            )
        }
        for (recipient in state.confirmedRecipients) {
            row(
                "+${recipient.phoneNumber.countryCode} ${recipient.phoneNumber.phoneNumber}",
                "joined",
                recipient.keyCode ?: "-",
                if (recipient.canShare) "May invite" else "-",
                recipient.pushedAt.toString(),
                recipient.confirmedAt.toString(),
                recipient.fullName
            )
        }
    }
}
