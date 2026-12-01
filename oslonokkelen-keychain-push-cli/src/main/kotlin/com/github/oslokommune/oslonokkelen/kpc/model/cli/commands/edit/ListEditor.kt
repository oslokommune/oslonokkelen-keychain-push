package com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.edit

import com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.push.ListFile
import com.github.oslokommune.oslonokkelen.push.v3.PhoneNumber
import com.github.oslokommune.oslonokkelen.push.v3.PushList
import com.github.oslokommune.oslonokkelen.push.v3.PushListState

/**
 * The members of a list while they are edited, and how they differ from [start]. Everything else about the list is
 * kept as it is. Members keep their order, and new ones go last.
 *
 * @param state The list as backend holds it, when the editing started from there. It tells where each member is and
 * who their guests are.
 */
class ListEditor(
    private val start: ListFile,
    private val state: PushListState? = null
) {

    private val current = start.members.toMutableList()

    val listId: String
        get() = start.id

    val title: String
        get() = start.title

    val members: List<PushList.Member>
        get() = current.toList()

    val knowsStatus: Boolean
        get() = state != null

    fun status(phoneNumber: PhoneNumber): PushListState.Member? {
        return state?.members?.firstOrNull { member -> member.phoneNumber == phoneNumber }
    }

    fun guestsOf(phoneNumber: PhoneNumber): List<PushListState.Guest> {
        return state?.guests.orEmpty().filter { guest -> guest.invitedBy == phoneNumber }
    }

    fun add(phoneNumber: PhoneNumber, canInviteGuests: Boolean) {
        if (find(phoneNumber) != null) {
            throw EditException("$phoneNumber is already on the list")
        }
        current.add(PushList.Member(phoneNumber = phoneNumber, canInviteGuests = canInviteGuests))
    }

    fun remove(phoneNumber: PhoneNumber) {
        if (!current.removeIf { member -> member.phoneNumber == phoneNumber }) {
            throw EditException("$phoneNumber isn't on the list")
        }
    }

    /**
     * Lets the member invite guests if they couldn't, and the other way around.
     */
    fun toggleGuests(phoneNumber: PhoneNumber): PushList.Member {
        val index = current.indexOfFirst { member -> member.phoneNumber == phoneNumber }
        if (index < 0) {
            throw EditException("$phoneNumber isn't on the list")
        }
        val toggled = current[index].copy(canInviteGuests = !current[index].canInviteGuests)
        current[index] = toggled
        return toggled
    }

    /**
     * Members picked by their number in [members] (from 1, like `2`, `1 3` or `2-4`) or by phone number, with commas
     * between phone numbers.
     */
    fun select(input: String): List<PhoneNumber> {
        val selected = mutableListOf<PhoneNumber>()

        for (part in input.split(',').map { part -> part.trim() }.filter { part -> part.isNotEmpty() }) {
            if (positions.matches(part)) {
                for (token in part.split(Regex("\\s+"))) {
                    val (first, last) = token.split('-').let { bounds -> bounds.first().toInt() to bounds.last().toInt() }
                    for (position in first..last) {
                        val member = current.getOrNull(position - 1) ?: throw EditException("There is no member $position, the list has ${current.size}")
                        selected.add(member.phoneNumber)
                    }
                }
            } else {
                val phoneNumber = PhoneNumberInput.parse(part)
                selected.add(find(phoneNumber)?.phoneNumber ?: throw EditException("$phoneNumber isn't on the list"))
            }
        }

        if (selected.isEmpty()) {
            throw EditException("Pick members by their number, like 2 or 1-3, or by phone number")
        }
        return selected.distinct()
    }

    fun changeOf(phoneNumber: PhoneNumber): Change? {
        val now = find(phoneNumber) ?: return null
        val before = start.members.firstOrNull { member -> member.phoneNumber == phoneNumber }
        return when {
            before == null -> Change.ADDED
            before.canInviteGuests != now.canInviteGuests -> Change.GUESTS
            else -> null
        }
    }

    fun changes(): Changes {
        val before = start.members.map { member -> member.phoneNumber }.toSet()
        val now = current.map { member -> member.phoneNumber }.toSet()

        return Changes(
            added = current.filter { member -> member.phoneNumber !in before },
            removed = start.members.filter { member -> member.phoneNumber !in now }.distinctBy { member -> member.phoneNumber },
            guestsChanged = current.filter { member -> changeOf(member.phoneNumber) == Change.GUESTS }
        )
    }

    /**
     * The list as it was, with the members as they are now.
     */
    fun result(): ListFile {
        return start.copy(members = members)
    }

    private fun find(phoneNumber: PhoneNumber): PushList.Member? {
        return current.firstOrNull { member -> member.phoneNumber == phoneNumber }
    }

    enum class Change {
        ADDED,
        GUESTS
    }

    data class Changes(
        val added: List<PushList.Member>,
        val removed: List<PushList.Member>,
        val guestsChanged: List<PushList.Member>
    ) {

        val isEmpty: Boolean
            get() = added.isEmpty() && removed.isEmpty() && guestsChanged.isEmpty()

        val count: Int
            get() = added.size + removed.size + guestsChanged.size
    }

    private companion object {
        // Positions are short, so a phone number is never read as one
        val positions = Regex("^\\d{1,4}(-\\d{1,4})?(\\s+\\d{1,4}(-\\d{1,4})?)*$")
    }
}
