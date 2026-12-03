package com.github.oslokommune.oslonokkelen.push.v3

import kotlinx.datetime.LocalDateTime
import kotlinx.serialization.Serializable

/**
 * A list as it is pushed with [OslonokkelenPushV3Client.pushList]. Pushing a list replaces everything about it, so
 * leaving out a member removes them, and leaving out the description or the links removes those.
 *
 * Backend validates the list and answers with what is wrong, see [PushV3Exception]. This class doesn't repeat those
 * rules, so they live in one place.
 *
 * @property title Shown in the app and used in the SMS, so it must not contain personal information.
 * @property description Markdown shown in the app.
 * @property rules When each asset opens for everyone on the list. At least one.
 * @property members The phone numbers that get an invitation by SMS. At least one, each number once.
 * @property sourceVersion Your own version of the list, or a checksum of it: at most 64 visible ASCII characters (no
 * spaces). Backend never reads it, only answers with it in [ListIndex], so you can push only the lists whose source
 * version differs from what you have. Leaving it out removes it.
 */
@Serializable
data class PushList(
    val title: String,
    val description: String? = null,
    val links: List<Link> = emptyList(),
    val rules: List<Rule>,
    val members: List<Member>,
    val sourceVersion: String? = null
) {

    /**
     * @property title Shown on a button in the app, 2-20 characters.
     * @property url Starts with `https://`, `tel:` or `mailto:`.
     */
    @Serializable
    data class Link(
        val title: String,
        val url: String
    )

    /**
     * One asset from one time until another. A key opens the asset whenever one of its rules is running.
     *
     * @property asset One of the asset ids in [SystemDescription.assets].
     * @property from Local date and time where the door is. Inclusive.
     * @property until Local date and time where the door is. Inclusive, and after [from].
     */
    @Serializable
    data class Rule(
        val asset: String,
        @Serializable(with = RuleTimeSerializer::class)
        val from: LocalDateTime,
        @Serializable(with = RuleTimeSerializer::class)
        val until: LocalDateTime
    )

    /**
     * @property canInviteGuests Whether the person who joins as this member may invite guests in the app.
     */
    @Serializable
    data class Member(
        val phoneNumber: PhoneNumber,
        val canInviteGuests: Boolean
    )
}

/**
 * @property countryCode Digits only, without a `+`, like `"47"`.
 * @property number Digits only.
 */
@Serializable
data class PhoneNumber(
    val countryCode: String,
    val number: String
) {

    override fun toString(): String {
        return "+$countryCode $number"
    }
}
