package com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.edit

import com.github.oslokommune.oslonokkelen.kpc.model.cli.cli.CliOutput
import com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.push.ListFile
import com.github.oslokommune.oslonokkelen.push.v3.PhoneNumber
import com.github.oslokommune.oslonokkelen.push.v3.PushList
import kotlinx.datetime.LocalDateTime
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

internal class MemberMenuTest {

    private val kari = PhoneNumber(countryCode = "47", number = "12345678")
    private val ola = PhoneNumber(countryCode = "47", number = "87654321")

    private val start = ListFile(
        id = "booking-4711",
        title = "Møterom 3",
        rules = listOf(PushList.Rule(asset = "room-3", from = LocalDateTime.parse("2026-12-15T15:00"), until = LocalDateTime.parse("2026-12-15T17:00"))),
        members = listOf(
            PushList.Member(phoneNumber = kari, canInviteGuests = true),
            PushList.Member(phoneNumber = ola, canInviteGuests = false)
        )
    )

    /**
     * Answers each question with the next of [answers], and runs out like ctrl-d does.
     */
    private class ScriptedPrompter(vararg answers: Any) : Prompter {

        private val remaining = ArrayDeque(answers.toList())
        val said = mutableListOf<String>()

        override fun ask(question: String, default: String?): String? {
            return (remaining.removeFirstOrNull() as String?)?.ifEmpty { default ?: "" }
        }

        override fun confirm(question: String, default: Boolean): Boolean? {
            return remaining.removeFirstOrNull() as Boolean?
        }

        override fun say(message: String) {
            said.add(message)
        }
    }

    @Test
    fun `Members are added, removed and toggled until done`() {
        val editor = ListEditor(start)
        val prompter = ScriptedPrompter(
            "a",
            "99 88 77 66",
            true,
            "r 2",
            "g",
            "1",
            "d"
        )

        val outcome = MemberMenu(editor, prompter, CliOutput()).run()

        assertThat(outcome).isEqualTo(MemberMenu.Outcome.DONE)
        assertThat(editor.members).containsExactly(
            PushList.Member(kari, canInviteGuests = false),
            PushList.Member(PhoneNumber("47", "99887766"), canInviteGuests = true)
        )
    }

    @Test
    fun `A mistake is explained and the menu goes on`() {
        val editor = ListEditor(start)
        val prompter = ScriptedPrompter("a 12345678", "r 9", "d")

        val outcome = MemberMenu(editor, prompter, CliOutput()).run()

        assertThat(outcome).isEqualTo(MemberMenu.Outcome.DONE)
        assertThat(prompter.said).contains("+47 12345678 is already on the list", "There is no member 9, the list has 2")
        assertThat(editor.changes().isEmpty).isTrue()
    }

    @Test
    fun `Quitting with changes must be confirmed`() {
        val editor = ListEditor(start)
        val prompter = ScriptedPrompter("r 1", "q", false, "q", true)

        val outcome = MemberMenu(editor, prompter, CliOutput()).run()

        assertThat(outcome).isEqualTo(MemberMenu.Outcome.QUIT)
        assertThat(prompter.said).contains("Removed +47 12345678")
    }

    @Test
    fun `Input ending quits`() {
        val outcome = MemberMenu(ListEditor(start), ScriptedPrompter(), CliOutput()).run()

        assertThat(outcome).isEqualTo(MemberMenu.Outcome.QUIT)
    }
}
