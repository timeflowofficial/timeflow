package com.timeflow.domain.sync

import com.timeflow.domain.model.SyncStatus

enum class SyncMergeAction {
    ACCEPT_REMOTE,
    KEEP_LOCAL,
    MARK_SYNCED,
    RECORD_CONFLICT,
}

data class SyncMetadata(
    val version: Long,
    val updatedAt: Long,
    val deletedAt: Long?,
    val syncStatus: SyncStatus,
    val payloadSignature: String,
)

/**
 * Explicit multi-device conflict resolution policy replacing silent last-write-wins overwrites.
 */
object ConflictResolver {

    fun decide(local: SyncMetadata?, remote: SyncMetadata): SyncMergeAction {
        if (local == null) return SyncMergeAction.ACCEPT_REMOTE

        // Identical content already converged
        if (local.payloadSignature == remote.payloadSignature && local.deletedAt == remote.deletedAt) {
            return SyncMergeAction.MARK_SYNCED
        }

        // No pending local change -> safe to fast-forward from remote
        if (local.syncStatus == SyncStatus.SYNCED) {
            return if (remote.updatedAt >= local.updatedAt || remote.version >= local.version) {
                SyncMergeAction.ACCEPT_REMOTE
            } else {
                SyncMergeAction.KEEP_LOCAL
            }
        }

        // Local has pending offline changes AND remote also diverged to a newer version -> surface explicit conflict
        if (local.syncStatus == SyncStatus.PENDING && remote.version > local.version) {
            return SyncMergeAction.RECORD_CONFLICT
        }

        // Local version is ahead or equal while pending -> push local
        if (local.syncStatus == SyncStatus.PENDING && local.version >= remote.version) {
            return if (remote.updatedAt > local.updatedAt + 60_000L) {
                SyncMergeAction.RECORD_CONFLICT
            } else {
                SyncMergeAction.KEEP_LOCAL
            }
        }

        return SyncMergeAction.RECORD_CONFLICT
    }
}
