package com.floribe2000.climbinggear.core.sync

import com.floribe2000.climbinggear.core.FallbackEnumSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlin.time.Instant

enum class MutationOp { CREATE, UPDATE, DELETE }

/**
 * One change made on a client, waiting in its outbox until the server has answered.
 *
 * @property mutationId created once and reused for every retry, so the server can recognise repeated mutations
 * @property entity [SyncEntity.name]
 * @property recordId id of the record; for [MutationOp.CREATE] the same as `id` in [payload]
 * @property payload the whole record for [MutationOp.CREATE], only the changed fields for [MutationOp.UPDATE]
 * (see [RecordPatch]), empty for [MutationOp.DELETE]
 * @property baseUpdatedAt `updatedAt` of the record when the user started from it; null if the server has not
 * confirmed the record yet. The server compares it with the last change that came from outside this push, so several
 * edits made offline to the same record do not count as conflicts with each other.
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

enum class MutationStatus {
    APPLIED,

    /** The mutation was processed earlier and its answer got lost. Nothing was changed. */
    ALREADY_APPLIED,

    /** Applied, but the record had been changed elsewhere since `baseUpdatedAt`. Worth a notice to the user. */
    OVERWROTE_NEWER,

    /** Final: the client moves the mutation to its dead letters and restores the server's record. */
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

    /** The server does not know this entity. */
    UNKNOWN_ENTITY,

    /** Sent by a newer server; not to be sent by this one. */
    UNKNOWN,
}

internal object RejectionReasonSerializer :
    FallbackEnumSerializer<RejectionReason>("RejectionReason", RejectionReason.entries, RejectionReason.UNKNOWN)

/**
 * The answer to one [Mutation]. `POST /sync/push` returns a list of these, in the order of the request.
 *
 * @property reason set if and only if [result] is [MutationStatus.REJECTED]
 * @property current only for rejected mutations: what the server has for this record, so the client can undo its local
 * change. Null if the server has no such record or the user may not see it; the client then removes its local copy.
 */
@Serializable
data class MutationResult(
    val mutationId: String,
    val result: MutationStatus,
    val reason: RejectionReason? = null,
    val current: Change? = null,
)
