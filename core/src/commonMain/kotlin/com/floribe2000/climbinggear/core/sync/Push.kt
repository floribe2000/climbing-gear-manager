package com.floribe2000.climbinggear.core.sync

import com.floribe2000.climbinggear.core.FallbackEnumSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlin.time.Instant

/** A new value needs a higher `minClientVersion`; there is no fallback as for the enums of the records. */
enum class MutationOp { CREATE, UPDATE, DELETE }

/**
 * One change made on a client, waiting in its outbox until the server has answered.
 *
 * @property mutationId created once and reused for every retry, so the server can recognise repeated mutations
 * @property entity [SyncEntity.name]
 * @property recordId id of the record; for [MutationOp.CREATE] the same as `id` in [payload]
 * @property payload the whole record for [MutationOp.CREATE], only the changed fields for [MutationOp.UPDATE]
 * (both made by [RecordPatch]), empty for [MutationOp.DELETE]
 * @property baseUpdatedAt `updatedAt` of the server's record that the change is based on; null as long as the server
 * has not confirmed the record. If the record has been changed since, the answer is
 * [MutationStatus.OVERWROTE_NEWER]. Changes made by earlier mutations of the same push do not count. After every push
 * the client replaces this value in its remaining mutations of the record with [MutationResult.updatedAt]. That way
 * the user's own edits never look like conflicts with each other.
 */
@Serializable
data class Mutation(
    val mutationId: String,
    val entity: String,
    val op: MutationOp,
    val recordId: String,
    val payload: JsonObject = JsonObject(emptyMap()),
    val baseUpdatedAt: Instant? = null,
)

/** Body of `POST /sync/push`. Mutations are applied in this order. */
@Serializable
data class PushRequest(
    val mutations: List<Mutation>,
)

/** A new value needs a higher `minClientVersion`, like one of [MutationOp]. */
enum class MutationStatus {
    APPLIED,

    /**
     * The mutation was applied earlier and its answer got lost. Nothing was changed. If the earlier answer was
     * [REJECTED], the server has to answer [REJECTED] again, or the client would believe that its change was saved.
     */
    ALREADY_APPLIED,

    /** Applied, but the record had been changed elsewhere since `baseUpdatedAt`. Worth a notice to the user. */
    OVERWROTE_NEWER,

    /**
     * The client moves the mutation to its dead letters, restores the server's record and tells the user. If a
     * [MutationOp.CREATE] is rejected, the later mutations of that record go to the dead letters as well. They keep
     * their payload, so nothing the user entered is lost. Not final for [RejectionReason.UNKNOWN_ENTITY].
     */
    REJECTED,
    ;

    /** Whether the change is on the server and the mutation can leave the outbox. */
    val isApplied: Boolean get() = this != REJECTED
}

/** Why a mutation was rejected. A fixed set, so that the app can explain it in the user's language. */
@Serializable(with = RejectionReasonSerializer::class)
enum class RejectionReason {
    /** The record belongs to somebody else, or the entity can only be changed by admins. */
    FORBIDDEN,

    /** Malformed payload or a value that breaks a rule of the contract. */
    INVALID_PAYLOAD,

    /**
     * Update of a record that does not exist or has been deleted. Deleting such a record is not an error: the result
     * is what the user wanted.
     */
    NOT_FOUND,

    /** Create with an id that is already taken. */
    ALREADY_EXISTS,

    /** The server is older than the app. The mutation stays in the outbox and is sent again later. */
    UNKNOWN_ENTITY,

    /** Sent by a newer server; not to be sent by this one. */
    UNKNOWN,
}

internal object RejectionReasonSerializer :
    FallbackEnumSerializer<RejectionReason>("RejectionReason", RejectionReason.entries, RejectionReason.UNKNOWN)

/**
 * Answer to `POST /sync/push`.
 *
 * @property results one for every mutation, in the order of the request
 */
@Serializable
data class PushResponse(
    val results: List<MutationResult>,
)

/**
 * The answer to one [Mutation].
 *
 * @property updatedAt `updatedAt` of the record after this mutation, also for [MutationStatus.ALREADY_APPLIED]. Null if
 * the mutation was rejected or there is no record, for example because it had been deleted before.
 * @property reason set if and only if [result] is [MutationStatus.REJECTED]
 * @property current only for rejected mutations: what the server has for this record, so the client can undo its local
 * change. Null if the server has no such record or the user may not see it; the client then removes its local copy,
 * which lives on in the dead letters.
 */
@Serializable
data class MutationResult(
    val mutationId: String,
    val result: MutationStatus,
    val updatedAt: Instant? = null,
    val reason: RejectionReason? = null,
    val current: Change? = null,
)
