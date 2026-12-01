package com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.push

import com.charleskorn.kaml.Yaml
import com.github.oslokommune.oslonokkelen.kpc.model.cli.cli.CliException
import com.github.oslokommune.oslonokkelen.push.AssetId
import com.github.oslokommune.oslonokkelen.push.Permission
import com.github.oslokommune.oslonokkelen.push.Recipient
import com.github.oslokommune.oslonokkelen.push.TimeInterval
import com.github.oslokommune.oslonokkelen.push.v3.PhoneNumber
import com.github.oslokommune.oslonokkelen.push.v3.PushList
import kotlinx.datetime.LocalDateTime
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import java.nio.file.Files
import java.nio.file.Paths
import com.github.oslokommune.oslonokkelen.push.PhoneNumber as V2PhoneNumber

internal class ListFileTest {

    private val afternoon = TimeInterval(start = LocalDateTime.parse("2026-12-15T15:00"), end = LocalDateTime.parse("2026-12-15T17:00"))
    private val evening = TimeInterval(start = LocalDateTime.parse("2026-12-15T18:00"), end = LocalDateTime.parse("2026-12-15T20:00"))

    private val list = ListFile(
        id = "booking-4711",
        title = "Møterom 3",
        description = "Ta av deg skoene før du går inn.",
        links = listOf(PushList.Link(title = "Se booking", url = "https://booking.example.com/bookings/4711")),
        rules = listOf(
            PushList.Rule(asset = "main-entrance", from = afternoon.start, until = afternoon.end),
            PushList.Rule(asset = "room-3", from = afternoon.start, until = afternoon.end),
            PushList.Rule(asset = "room-3", from = evening.start, until = evening.end)
        ),
        members = listOf(
            PushList.Member(phoneNumber = PhoneNumber(countryCode = "47", number = "12345678"), canInviteGuests = true),
            PushList.Member(phoneNumber = PhoneNumber(countryCode = "47", number = "87654321"), canInviteGuests = false)
        )
    )

    @Test
    fun `The sample file can be read`() {
        val yaml = Files.readString(Paths.get("sample-list.yaml"))
        val sample = Yaml.default.decodeFromString(ListFile.serializer(), yaml)

        assertThat(sample.id).isEqualTo("booking-4711")
        assertThat(sample.rules).containsExactly(
            PushList.Rule(asset = "main-entrance", from = afternoon.start, until = afternoon.end),
            PushList.Rule(asset = "room-3", from = afternoon.start, until = afternoon.end)
        )
        assertThat(sample.members.map { member -> member.canInviteGuests }).containsExactly(true, false)
    }

    @Test
    fun `A list pushed with v3 is the file without its id`() {
        assertThat(list.toV3()).isEqualTo(
            PushList(
                title = list.title,
                description = list.description,
                links = list.links,
                rules = list.rules,
                members = list.members
            )
        )
    }

    @Test
    fun `Rules with the same times are one v2 permission, and a member who may invite guests is a recipient who can share`() {
        val v2 = list.toV2()

        assertThat(v2.id.id).isEqualTo("booking-4711")
        assertThat(v2.information?.content).isEqualTo("Ta av deg skoene før du går inn.")
        assertThat(v2.link?.title).isEqualTo("Se booking")
        assertThat(v2.permissions).containsExactly(
            Permission(afternoon, listOf(AssetId("main-entrance"), AssetId("room-3"))),
            Permission(evening, listOf(AssetId("room-3")))
        )
        assertThat(v2.recipients).containsExactly(
            Recipient(V2PhoneNumber(countryCode = "47", phoneNumber = "12345678"), canShare = true),
            Recipient(V2PhoneNumber(countryCode = "47", phoneNumber = "87654321"), canShare = false)
        )
    }

    @Test
    fun `v2 has room for one link`() {
        val twoLinks = list.copy(links = list.links + PushList.Link(title = "Avbestill", url = "https://booking.example.com/cancel"))

        assertThatThrownBy { twoLinks.toV2() }
            .isInstanceOf(CliException::class.java)
            .hasMessageContaining("at most one link")
    }

    @Test
    fun `A saved list reads back the same, without the fields left at their defaults`() {
        val bare = list.copy(description = null, links = emptyList())
        val yaml = bare.toYaml()

        assertThat(yaml).doesNotContain("description", "links")
        assertThat(yaml).contains("countryCode: \"47\"")
        assertThat(Yaml.default.decodeFromString(ListFile.serializer(), yaml)).isEqualTo(bare)
        assertThat(Yaml.default.decodeFromString(ListFile.serializer(), list.toYaml())).isEqualTo(list)
    }
}
