package com.example.broadcast.data.repository

import com.example.broadcast.data.local.FavoriteDao
import com.example.broadcast.data.local.FavoriteEntity
import com.example.broadcast.data.model.Channel
import com.example.broadcast.data.model.SourceType
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Offline-first 즐겨찾기 저장소.
 * - 쓰기: Room에 즉시 반영(낙관적 UI) 후 isSynced=false로 표시, 실제 Firestore 반영은 SyncWorker가 담당.
 * - 읽기: UI는 항상 observeFavorites()(Room)를 구독한다. Firestore를 직접 구독하지 않는다.
 * - 원격 변경 수신: attachRemoteListener()가 Firestore snapshot listener로 받아 updatedAt LWW로 병합.
 * (동기화 시퀀스는 docs/DATA_SCHEMA.md 4절 참고)
 */
class FavoriteRepository(
    private val dao: FavoriteDao,
    private val firestore: FirebaseFirestore,
    private val uid: String
) {
    private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val favoritesCollection
        get() = firestore.collection("users").document(uid).collection("favorites")

    fun observeFavorites(): Flow<List<FavoriteEntity>> = dao.observeFavorites()

    suspend fun toggleFavorite(channel: Channel, isFavorite: Boolean) {
        val now = System.currentTimeMillis()
        dao.upsert(
            FavoriteEntity(
                channelId = channel.channelId,
                channelName = channel.channelName,
                sourceType = if (channel.sourceType == SourceType.MUSIC) "music" else "terrestrial",
                stationCode = channel.stationCode,
                imageUrl = channel.imageUrl,
                description = channel.description,
                addedAt = now,
                updatedAt = now,
                isDeleted = !isFavorite,
                isSynced = false
            )
        )
        // 실제 프로덕션에서는 WorkManager로 enqueue하여 네트워크 제약/재시도를 위임해야 한다.
        // 여기서는 흐름을 보여주기 위해 백그라운드로 즉시 push를 시도한다.
        repoScope.launch { runCatching { pushPendingChanges() } }
    }

    /** SyncWorker(또는 즉시 호출)에서 실행: 로컬 pending 변경을 Firestore로 push */
    suspend fun pushPendingChanges() {
        val pending = dao.getPendingSync()
        for (entity in pending) {
            favoritesCollection.document(entity.channelId)
                .set(entity.toFirestoreMap(), SetOptions.merge())
                .await()
            dao.markSynced(entity.channelId)
            if (entity.isDeleted) {
                dao.purgeIfSynced(entity.channelId)
            }
        }
    }

    /**
     * 다른 기기에서의 변경 + 최초 스냅샷을 실시간으로 받아 Room에 LWW 병합.
     * 최초 attach 시 Firestore가 기존 문서 전체를 "추가"로 한 번에 보내주므로,
     * 로컬 DB가 비어있는 상태(앱 재설치, 마이그레이션으로 인한 초기화 등)에서도
     * 이 호출 한 번으로 즐겨찾기가 복구된다.
     */
    fun attachRemoteListener() {
        favoritesCollection.addSnapshotListener { snapshot, _ ->
            snapshot?.documentChanges?.forEach { change ->
                val remote = change.document.toFavoriteEntity() ?: return@forEach
                repoScope.launch { mergeRemoteChange(remote) }
            }
        }
    }

    /** LWW 병합: 로컬에 없거나, 로컬보다 원격이 더 최신이면(updatedAt) 반영한다. */
    private suspend fun mergeRemoteChange(remote: FavoriteEntity) {
        val local = dao.getByChannelId(remote.channelId)
        if (local == null || remote.updatedAt >= local.updatedAt) {
            dao.upsert(remote.copy(isSynced = true))
        }
    }
}

private fun FavoriteEntity.toFirestoreMap(): Map<String, Any?> = mapOf(
    "channelId" to channelId,
    "channelName" to channelName,
    "sourceType" to sourceType,
    "stationCode" to stationCode,
    "imageUrl" to imageUrl,
    "description" to description,
    "addedAt" to addedAt,
    "updatedAt" to updatedAt,
    "isDeleted" to isDeleted
)

private fun DocumentSnapshot.toFavoriteEntity(): FavoriteEntity? {
    val channelId = id
    val channelName = getString("channelName") ?: return null
    return FavoriteEntity(
        channelId = channelId,
        channelName = channelName,
        sourceType = getString("sourceType") ?: "terrestrial",
        stationCode = getString("stationCode"),
        imageUrl = getString("imageUrl"),
        description = getString("description"),
        addedAt = getLong("addedAt") ?: 0L,
        updatedAt = getLong("updatedAt") ?: 0L,
        isDeleted = getBoolean("isDeleted") ?: false,
        isSynced = true
    )
}
