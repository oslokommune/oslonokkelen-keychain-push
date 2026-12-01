package com.github.oslokommune.oslonokkelen.push.v3

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlin.time.Instant

/**
 * A list as backend holds it: what was pushed, and where each member and guest is. The answer to
 * [OslonokkelenPushV3Client.findList] and [OslonokkelenPushV3Client.pushList].
 *
 * @property version Moves when what was pushed changes and when someone joins. Compare it for a change, not for
 * being higher: a list deleted and pushed again starts over.
 * @property rules Sorted by `from` and then by asset.
 * @property members Sorted by phone number.
 * @property guests People a member invited in the app, once they have joined. Sorted by when they joined.
 */
@Serializable
data class PushListState(
    val id: String,
    val version: Long,
    val title: String,
    val description: String? = null,
    val links: List<PushList.Link> = emptyList(),
    val rules: List<PushList.Rule> = emptyList(),
    val members: List<Member> = emptyList(),
    val guests: List<Guest> = emptyList()
) {

    /**
     * @property code The code in the invitation. A member who has joined has it only when backend still has it.
     * @property joinedAt Only for a member who has joined.
     * @property name The name of the person who joined, who isn't necessarily the owner of the phone number.
     */
    @Serializable
    data class Member(
        val phoneNumber: PhoneNumber,
        val canInviteGuests: Boolean,
        val status: Status,
        val code: String? = null,
        @Serializable(with = InstantSerializer::class)
        val invitedAt: Instant,
        @Serializable(with = InstantSerializer::class)
        val joinedAt: Instant? = null,
        val name: String? = null
    )

    /**
     * Where a member is. [UNKNOWN] is a status this version of the client doesn't know yet.
     */
    @Serializable(with = StatusSerializer::class)
    enum class Status(val value: String?) {
        INVITED("invited"),
        JOINED("joined"),
        UNKNOWN(null)
    }

    /**
     * @property invitedBy The phone number of the member who invited them.
     */
    @Serializable
    data class Guest(
        val invitedBy: PhoneNumber,
        @Serializable(with = InstantSerializer::class)
        val joinedAt: Instant,
        val name: String
    )
}

/**
 * Answer to [OslonokkelenPushV3Client.describeSystem].
 *
 * @property assets The assets the system may use in rules, sorted by id.
 */
@Serializable
data class SystemDescription(
    val id: String,
    val name: String,
    val assets: List<Asset> = emptyList(),
    val limits: Limits
) {

    /**
     * @property opens What the asset opens.
     */
    @Serializable
    data class Asset(
        val id: String,
        val opens: List<Operation> = emptyList()
    )

    /**
     * Something an asset opens, like a door.
     *
     * @property name Written as `"<place>: <door>"`.
     * @property imageUri An image of the door, or of the place when the door has none. Null when neither has one.
     */
    @Serializable
    data class Operation(
        val name: String,
        val imageUri: String? = null
    )

    @Serializable
    data class Limits(
        val maxMembersPerList: Int,
        val maxRulesPerList: Int,
        val maxLinksPerList: Int
    )
}

/**
 * Answer to [OslonokkelenPushV3Client.listLists]: every list of the system with its version, sorted by id.
 */
@Serializable
data class ListIndex(
    val lists: List<Entry>
) {

    @Serializable
    data class Entry(
        val id: String,
        val version: Long
    )
}

/**
 * Answer to [OslonokkelenPushV3Client.findListEvents]: what has happened to a list, from its log in backend.
 *
 * @property events Oldest first.
 */
@Serializable
data class ListEvents(
    val events: List<Event>
) {

    /**
     * @property timestamp When it happened. Backend has it with whole seconds.
     * @property title One line saying what happened, in Norwegian, like `Inviterte +47 12345678`.
     */
    @Serializable
    data class Event(
        @Serializable(with = EpochSecondsSerializer::class)
        val timestamp: Instant,
        val title: String
    )
}

/**
 * An event's time, which backend sends as seconds since 1970-01-01T00:00:00Z.
 */
internal object EpochSecondsSerializer : KSerializer<Instant> {

    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("PushV3EpochSeconds", PrimitiveKind.LONG)

    override fun serialize(encoder: Encoder, value: Instant) {
        encoder.encodeLong(value.epochSeconds)
    }

    override fun deserialize(decoder: Decoder): Instant {
        return Instant.fromEpochSeconds(decoder.decodeLong())
    }
}

/**
 * Writes a rule's time with whole seconds, like backend answers with it, and reads any ISO local date and time.
 */
internal object RuleTimeSerializer : KSerializer<LocalDateTime> {

    private val format = LocalDateTime.Format {
        date(LocalDate.Formats.ISO)
        chars("T")
        hour()
        chars(":")
        minute()
        chars(":")
        second()
    }

    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("PushV3RuleTime", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: LocalDateTime) {
        encoder.encodeString(format.format(value))
    }

    override fun deserialize(decoder: Decoder): LocalDateTime {
        return LocalDateTime.parse(decoder.decodeString())
    }
}

/**
 * A moment, written in UTC like `2026-12-01T09:12:44Z`.
 */
internal object InstantSerializer : KSerializer<Instant> {

    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("PushV3Instant", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: Instant) {
        encoder.encodeString(value.toString())
    }

    override fun deserialize(decoder: Decoder): Instant {
        return Instant.parse(decoder.decodeString())
    }
}

/**
 * Reads a status this client doesn't know as [PushListState.Status.UNKNOWN] instead of failing, as clients are asked
 * to.
 */
internal object StatusSerializer : KSerializer<PushListState.Status> {

    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("PushV3MemberStatus", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: PushListState.Status) {
        encoder.encodeString(value.value ?: "unknown")
    }

    override fun deserialize(decoder: Decoder): PushListState.Status {
        val value = decoder.decodeString()
        return PushListState.Status.entries.firstOrNull { status -> status.value == value } ?: PushListState.Status.UNKNOWN
    }
}
