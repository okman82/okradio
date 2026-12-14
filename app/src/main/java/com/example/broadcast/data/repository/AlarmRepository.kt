package com.example.broadcast.data.repository

import com.example.broadcast.alarm.AlarmScheduler
import com.example.broadcast.data.local.AlarmDao
import com.example.broadcast.data.local.AlarmEntity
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
 * Offline-first 알람 저장소. FavoriteRepository와 같은 패턴(로컬 SSOT + Firestore push/pull, LWW 병합)이지만
 * 알람은 로컬 DB row 하나가 곧 "AlarmManager에 걸린 예약"이라는 OS 부수효과를 동반한다는 점이 다르다.
 * 그래서 원격 변경을 병합할 때마다 AlarmScheduler로 실제 예약도 함께 갱신/취소해줘야 한다.
 *
 * id(Room autoGenerate Long)는 기기마다 다를 수 있는 로컬 스케줄링 식별자라 병합 키로 쓸 수 없다.
 * 병합/Firestore 문서 id는 alarmUid(기기 독립적 UUID)를 쓴다.
 */
class AlarmRepository(
    private val dao: AlarmDao,
    private val firestore: FirebaseFirestore,
    private val uid: String,
    private val alarmScheduler: AlarmScheduler
) {
    private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val alarmsCollection
        get() = firestore.collection("users").document(uid).collection("alarms")

    fun observeAlarms(): Flow<List<AlarmEntity>> = dao.observeAlarms()

    /** 새 알람 추가 또는 기존 알람 수정. 저장 후 로컬 id가 채워진 최종 엔티티를 반환한다. */
    suspend fun save(alarm: AlarmEntity): AlarmEntity {
        val toSave = alarm.copy(updatedAt = System.currentTimeMillis(), isSynced = false)
        val savedId = if (toSave.id != 0L) {
            dao.update(toSave)
            toSave.id
        } else {
            dao.insert(toSave)
        }
        val saved = toSave.copy(id = savedId)
        repoScope.launch { runCatching { pushPendingChanges() } }
        return saved
    }

    /** 소프트 삭제 후 push. 실제 로컬 row 제거는 동기화 완료 후 purgeIfSynced가 한다. */
    suspend fun delete(alarm: AlarmEntity) {
        dao.update(alarm.copy(isDeleted = true, isSynced = false, updatedAt = System.currentTimeMillis()))
        repoScope.launch { runCatching { pushPendingChanges() } }
    }

    suspend fun pushPendingChanges() {
        val pending = dao.getPendingSync()
        for (entity in pending) {
            alarmsCollection.document(entity.alarmUid)
                .set(entity.toFirestoreMap(), SetOptions.merge())
                .await()
            dao.markSynced(entity.alarmUid)
            if (entity.isDeleted) {
                dao.purgeIfSynced(entity.alarmUid)
            }
        }
    }

    /** 다른 기기/재설치 복구용 실시간 병합. 최초 attach 시 기존 문서 전체를 한 번에 받는다. */
    fun attachRemoteListener() {
        alarmsCollection.addSnapshotListener { snapshot, _ ->
            snapshot?.documentChanges?.forEach { change ->
                val remote = change.document.toAlarmEntity() ?: return@forEach
                repoScope.launch { mergeRemoteChange(remote) }
            }
        }
    }

    /** LWW 병합 + 필요한 만큼만 AlarmManager 재예약/취소. */
    private suspend fun mergeRemoteChange(remote: AlarmEntity) {
        val local = dao.getByAlarmUid(remote.alarmUid)
        if (local != null && remote.updatedAt < local.updatedAt) return
        if (local == null && remote.isDeleted) return

        val merged = remote.copy(id = local?.id ?: 0L, isSynced = true)
        val localId = if (local != null) {
            dao.update(merged)
            local.id
        } else {
            dao.insert(merged)
        }

        if (merged.isDeleted || !merged.enabled) {
            if (local != null) alarmScheduler.cancel(localId)
        } else {
            alarmScheduler.schedule(merged.copy(id = localId))
        }
    }
}

private fun AlarmEntity.toFirestoreMap(): Map<String, Any?> = mapOf(
    "alarmUid" to alarmUid,
    "hour" to hour,
    "minute" to minute,
    "repeatDaysMask" to repeatDaysMask,
    "channelId" to channelId,
    "channelName" to channelName,
    "sourceType" to sourceType,
    "stationCode" to stationCode,
    "imageUrl" to imageUrl,
    "enabled" to enabled,
    "volume" to volume.toDouble(),
    "updatedAt" to updatedAt,
    "isDeleted" to isDeleted
)

private fun DocumentSnapshot.toAlarmEntity(): AlarmEntity? {
    val alarmUid = getString("alarmUid") ?: id
    val channelId = getString("channelId") ?: return null
    val hour = getLong("hour") ?: return null
    val minute = getLong("minute") ?: return null
    return AlarmEntity(
        id = 0,
        alarmUid = alarmUid,
        hour = hour.toInt(),
        minute = minute.toInt(),
        repeatDaysMask = (getLong("repeatDaysMask") ?: 0L).toInt(),
        channelId = channelId,
        channelName = getString("channelName") ?: "",
        sourceType = getString("sourceType") ?: "terrestrial",
        stationCode = getString("stationCode"),
        imageUrl = getString("imageUrl"),
        enabled = getBoolean("enabled") ?: true,
        volume = (getDouble("volume") ?: 1.0).toFloat(),
        updatedAt = getLong("updatedAt") ?: 0L,
        isDeleted = getBoolean("isDeleted") ?: false,
        isSynced = true
    )
}
