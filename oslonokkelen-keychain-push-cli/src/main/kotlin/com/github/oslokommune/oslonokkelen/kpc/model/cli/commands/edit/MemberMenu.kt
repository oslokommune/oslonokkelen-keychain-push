package com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.edit

import com.github.oslokommune.oslonokkelen.kpc.model.cli.cli.CliOutput
import com.github.oslokommune.oslonokkelen.push.v3.PushList

/**
 * Asks what to do with the members of [editor] until the person is done or quits. A command can carry its argument,
 * like `a 12345678`, `r 2` or `g 1-3`; without one the menu asks for it.
 */
class MemberMenu(
    private val editor: ListEditor,
    private val prompter: Prompter,
    private val out: CliOutput
) {

    enum class Outcome {
        DONE,
        QUIT
    }

    fun run(): Outcome {
        printMembers()
        printHelp()

        while (true) {
            val line = prompter.ask("Action") ?: return Outcome.QUIT
            val command = line.substringBefore(' ').lowercase()
            val argument = line.substringAfter(' ', missingDelimiterValue = "").trim()

            try {
                when (command) {
                    "a", "add" -> if (add(argument)) printMembers()
                    "r", "remove" -> if (remove(argument)) printMembers()
                    "g", "guests" -> if (toggleGuests(argument)) printMembers()
                    "l", "list" -> printMembers()
                    "d", "done" -> return Outcome.DONE
                    "q", "quit" -> if (mayQuit()) return Outcome.QUIT
                    else -> printHelp()
                }
            } catch (ex: EditException) {
                prompter.say(ex.message ?: "That didn't work")
            }
        }
    }

    fun printChanges() {
        val changes = editor.changes()
        if (changes.isEmpty) {
            prompter.say("No changes to the members")
            return
        }

        out.header("Changes", level = 2)
        for (member in changes.added) {
            prompter.say(" + ${member.phoneNumber}${if (member.canInviteGuests) " (may invite guests)" else ""}")
        }
        for (member in changes.removed) {
            prompter.say(" - ${member.phoneNumber}${aboutRemoved(member)}")
        }
        for (member in changes.guestsChanged) {
            prompter.say(" ~ ${member.phoneNumber} ${if (member.canInviteGuests) "may now invite guests" else "may no longer invite guests"}")
        }
    }

    private fun add(argument: String): Boolean {
        val input = argument.ifEmpty { prompter.ask("Phone number (+${PhoneNumberInput.DEFAULT_COUNTRY_CODE} unless you write another country code)") ?: return false }
        if (input.isBlank()) {
            return false
        }

        val phoneNumber = PhoneNumberInput.parse(input)
        if (editor.members.any { member -> member.phoneNumber == phoneNumber }) {
            throw EditException("$phoneNumber is already on the list")
        }
        val canInviteGuests = prompter.confirm("May $phoneNumber invite guests?", default = false) ?: return false

        editor.add(phoneNumber, canInviteGuests)
        prompter.say("Added $phoneNumber")
        return true
    }

    private fun remove(argument: String): Boolean {
        val input = argument.ifEmpty { prompter.ask("Remove which? (a number like 2 or 1-3, or a phone number)") ?: return false }
        if (input.isBlank()) {
            return false
        }

        for (phoneNumber in editor.select(input)) {
            val guests = editor.guestsOf(phoneNumber).size
            editor.remove(phoneNumber)
            prompter.say("Removed $phoneNumber" + if (guests > 0) ". Their $guests guest(s) lose their keys too once the list is pushed." else "")
        }
        return true
    }

    private fun toggleGuests(argument: String): Boolean {
        val input = argument.ifEmpty { prompter.ask("Toggle guests for which? (a number like 2 or 1-3, or a phone number)") ?: return false }
        if (input.isBlank()) {
            return false
        }

        for (phoneNumber in editor.select(input)) {
            val member = editor.toggleGuests(phoneNumber)
            prompter.say(if (member.canInviteGuests) "$phoneNumber may invite guests" else "$phoneNumber may not invite guests")
        }
        return true
    }

    private fun mayQuit(): Boolean {
        val changes = editor.changes()
        return changes.isEmpty || prompter.confirm("Quit and lose ${changes.count} change(s)?", default = false) ?: true
    }

    private fun printMembers() {
        val members = editor.members
        if (members.isEmpty()) {
            out.header("Members of ${editor.listId}", level = 2)
            prompter.say("No members yet")
        } else {
            out.table(caption = "Members of ${editor.listId}") {
                if (editor.knowsStatus) {
                    headers("#", "Phone number", "Guests", "Status", "Name", "Change")
                } else {
                    headers("#", "Phone number", "Guests", "Change")
                }

                for ((index, member) in members.withIndex()) {
                    val guests = if (member.canInviteGuests) "May invite" else "-"
                    val change = when (editor.changeOf(member.phoneNumber)) {
                        ListEditor.Change.ADDED -> "new"
                        ListEditor.Change.GUESTS -> "guests changed"
                        null -> "-"
                    }

                    if (editor.knowsStatus) {
                        val status = editor.status(member.phoneNumber)
                        row((index + 1).toString(), member.phoneNumber.toString(), guests, status?.status?.value ?: "-", status?.name ?: "-", change)
                    } else {
                        row((index + 1).toString(), member.phoneNumber.toString(), guests, change)
                    }
                }
            }
        }

        val removed = editor.changes().removed
        if (removed.isNotEmpty()) {
            prompter.say("Removed: " + removed.joinToString(", ") { member -> member.phoneNumber.toString() })
        }
    }

    private fun printHelp() {
        prompter.say("")
        prompter.say("[a]dd  [r]emove  [g]uests on/off  [l]ist  [d]one (save and push)  [q]uit")
        prompter.say("A command can take its argument directly, like: a 12345678, r 2, g 1-3")
    }

    private fun aboutRemoved(member: PushList.Member): String {
        val status = editor.status(member.phoneNumber) ?: return ""
        val guests = editor.guestsOf(member.phoneNumber).size
        val who = if (status.name != null) "${status.status.value ?: "unknown"} as ${status.name}" else status.status.value ?: "unknown"
        return if (guests > 0) " ($who, and $guests guest(s) lose their keys too)" else " ($who)"
    }
}
