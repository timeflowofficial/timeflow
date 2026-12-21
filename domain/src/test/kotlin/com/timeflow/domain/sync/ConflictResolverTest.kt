package com.timeflow.domain.sync

import com.timeflow.domain.model.SyncStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class ConflictResolverTest {

    @Test
    fun `missing local row accepts remote`() {
        val remote = SyncMetadata(version = 1, updatedAt = 1000, deletedAt = null, syncStatus = SyncStatus.SYNCED, payloadSignature = "a")
        assertEquals(SyncMergeAction.ACCEPT_REMOTE, ConflictResolver.decide(null, remote))
    }

    @Test
    fun `identical content marks synced`() {
        val local = SyncMetadata(version = 2, updatedAt = 1000, deletedAt = null, syncStatus = SyncStatus.PENDING, payloadSignature = "same")
        val remote = SyncMetadata(version = 2, updatedAt = 1050, deletedAt = null, syncStatus = SyncStatus.SYNCED, payloadSignature = "same")
        assertEquals(SyncMergeAction.MARK_SYNCED, ConflictResolver.decide(local, remote))
    }

    @Test
    fun `synced local row fast-forwards to newer remote`() {
        val local = SyncMetadata(version = 1, updatedAt = 1000, deletedAt = null, syncStatus = SyncStatus.SYNCED, payloadSignature = "old")
        val remote = SyncMetadata(version = 2, updatedAt = 2000, deletedAt = null, syncStatus = SyncStatus.SYNCED, payloadSignature = "new")
        assertEquals(SyncMergeAction.ACCEPT_REMOTE, ConflictResolver.decide(local, remote))
    }

    @Test
    fun `concurrent offline edit and higher remote version triggers conflict`() {
        val local = SyncMetadata(version = 2, updatedAt = 3000, deletedAt = null, syncStatus = SyncStatus.PENDING, payloadSignature = "localEdit")
        val remote = SyncMetadata(version = 3, updatedAt = 3100, deletedAt = null, syncStatus = SyncStatus.SYNCED, payloadSignature = "remoteEdit")
        assertEquals(SyncMergeAction.RECORD_CONFLICT, ConflictResolver.decide(local, remote))
    }

    @Test
    fun `pending local newer version keeps local for upload`() {
        val local = SyncMetadata(version = 4, updatedAt = 5000, deletedAt = null, syncStatus = SyncStatus.PENDING, payloadSignature = "localEdit")
        val remote = SyncMetadata(version = 3, updatedAt = 4000, deletedAt = null, syncStatus = SyncStatus.SYNCED, payloadSignature = "remoteOld")
        assertEquals(SyncMergeAction.KEEP_LOCAL, ConflictResolver.decide(local, remote))
    }
}
