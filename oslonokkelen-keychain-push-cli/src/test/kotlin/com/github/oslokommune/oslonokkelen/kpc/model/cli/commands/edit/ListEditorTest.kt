package com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.edit

import com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.push.ListFile
import com.github.oslokommune.oslonokkelen.push.v3.PhoneNumber
import com.github.oslokommune.oslonokkelen.push.v3.PushList
import kotlinx.datetime.LocalDateTime
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test

internal class ListEditorTest {

    private val kari = PhoneNumber(countryCode = "47", number = "12345678")
    private val ola = PhoneNumber(countryCode = "47", number = "87654321")
    private val nils = PhoneNumber(countryCode = "47", number = "11112222")

    private val start = ListFile(
        id = "booking-4711",
        title = "Møterom 3",
        rules = listOf(PushList.Rule(asset = "room-3", from = LocalDateTime.parse("2026-12-15T15:00"), until = LocalDateTime.parse("2026-12-15T17:00"))),
        members = listOf(
            PushList.Member(phoneNumber = kari, canInviteGuests = true),
            PushList.Member(phoneNumber = ola, canInviteGuests = false)
        )
    )

    @Test
    fun `Nothing has changed before anything is done`() {
        val editor = ListEditor(start)

        assertThat(editor.changes().isEmpty).isTrue()
        assertThat(editor.result()).isEqualTo(start)
    }

    @Test
    fun `Added, removed and toggled members are the changes, and the rest of the list is kept`() {
        val editor = ListEditor(start)

        editor.add(nils, canInviteGuests = false)
        editor.remove(ola)
        editor.toggleGuests(kari)

        val changes = editor.changes()
        assertThat(changes.added).containsExactly(PushList.Member(nils, canInviteGuests = false))
        assertThat(changes.removed).containsExactly(PushList.Member(ola, canInviteGuests = false))
        assertThat(changes.guestsChanged).containsExactly(PushList.Member(kari, canInviteGuests = false))
        assertThat(editor.result()).isEqualTo(
            start.copy(members = listOf(PushList.Member(kari, canInviteGuests = false), PushList.Member(nils, canInviteGuests = false)))
        )
    }

    @Test
    fun `A member removed and added again as they were is no change`() {
        val editor = ListEditor(start)

        editor.remove(ola)
        editor.add(ola, canInviteGuests = false)

        assertThat(editor.changes().isEmpty).isTrue()
    }

    @Test
    fun `Toggling guests twice is no change`() {
        val editor = ListEditor(start)

        editor.toggleGuests(kari)
        editor.toggleGuests(kari)

        assertThat(editor.changes().isEmpty).isTrue()
    }

    @Test
    fun `A phone number is on the list once`() {
        assertThatThrownBy { ListEditor(start).add(kari, canInviteGuests = false) }
            .isInstanceOf(EditException::class.java)
            .hasMessageContaining("already on the list")
    }

    @Test
    fun `Members are picked by position, range or phone number`() {
        val editor = ListEditor(start)
        editor.add(nils, canInviteGuests = false)

        assertThat(editor.select("2")).containsExactly(ola)
        assertThat(editor.select("1 3")).containsExactly(kari, nils)
        assertThat(editor.select("1-3")).containsExactly(kari, ola, nils)
        assertThat(editor.select("3, 1, 3")).containsExactly(nils, kari)
        assertThat(editor.select("87654321, +47 111 12 222")).containsExactly(ola, nils)
    }

    @Test
    fun `Picking someone who isn't there fails`() {
        val editor = ListEditor(start)

        assertThatThrownBy { editor.select("3") }.isInstanceOf(EditException::class.java).hasMessageContaining("no member 3")
        assertThatThrownBy { editor.select("11112222") }.isInstanceOf(EditException::class.java).hasMessageContaining("isn't on the list")
        assertThatThrownBy { editor.select(" , ") }.isInstanceOf(EditException::class.java)
    }
}
