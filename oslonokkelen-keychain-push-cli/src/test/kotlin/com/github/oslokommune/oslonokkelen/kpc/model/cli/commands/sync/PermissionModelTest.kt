package com.github.oslokommune.oslonokkelen.kpc.model.cli.commands.sync

import com.github.oslokommune.oslonokkelen.push.v3.PhoneNumber
import com.github.oslokommune.oslonokkelen.push.v3.PushList
import kotlinx.datetime.LocalDateTime
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

internal class PermissionModelTest {

    @Test
    fun `A permission pushed with v3 is one rule per asset, and a recipient who can share is a member who may invite guests`() {
        val model = PermissionModel(
            id = "booking-4711",
            title = "Møterom 3",
            recipients = listOf(
                PermissionModel.Recipient(PermissionModel.Recipient.PhoneNumber(countryCode = "47", phoneNumber = "12345678"), canShare = true),
                PermissionModel.Recipient(PermissionModel.Recipient.PhoneNumber(countryCode = "47", phoneNumber = "87654321"), canShare = null)
            ),
            permissions = listOf(
                PermissionModel.Permission(
                    assetIds = listOf("room-3", "main-entrance"),
                    fromDate = "2026-12-15",
                    untilDate = "2026-12-15",
                    fromTime = "15:00",
                    untilTime = "17:00"
                )
            ),
            information = PermissionModel.Information(content = "Ta av deg skoene før du går inn."),
            link = PermissionModel.Link(title = "Se booking", uri = "https://booking.example.com/bookings/4711")
        )

        assertThat(model.toV3()).isEqualTo(
            PushList(
                title = "Møterom 3",
                description = "Ta av deg skoene før du går inn.",
                links = listOf(PushList.Link(title = "Se booking", url = "https://booking.example.com/bookings/4711")),
                rules = listOf(
                    PushList.Rule(asset = "room-3", from = LocalDateTime.parse("2026-12-15T15:00"), until = LocalDateTime.parse("2026-12-15T17:00")),
                    PushList.Rule(asset = "main-entrance", from = LocalDateTime.parse("2026-12-15T15:00"), until = LocalDateTime.parse("2026-12-15T17:00"))
                ),
                members = listOf(
                    PushList.Member(phoneNumber = PhoneNumber(countryCode = "47", number = "12345678"), canInviteGuests = true),
                    PushList.Member(phoneNumber = PhoneNumber(countryCode = "47", number = "87654321"), canInviteGuests = false)
                )
            )
        )
    }
}
