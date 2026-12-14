package com.example.broadcast.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 예약 알람. 지정한 시각(hour:minute)에 channelId 채널을 자동으로 재생 시작한다.
 * repeatDaysMask == 0 이면 1회성(울리고 나면 enabled=false로 꺼짐), 아니면 Calendar.DAY_OF_WEEK
 * 비트(1 shl Calendar.MONDAY 등)를 OR한 반복 요일 마스크.
 * 채널 정보(channelName/imageUrl 등)는 즐겨찾기와 마찬가지로 등록 시점 스냅샷을 저장해둔다 —
 * 알람이 울릴 때 카탈로그를 다시 fetch하지 않고 바로 재생할 수 있어야 하기 때문.
 *
 * id(Room autoGenerate Long)는 기기 로컬 AlarmManager 요청 코드용이라 기기마다 다를 수 있다.
 * Firestore 동기화/병합 키는 alarmUid(기기 독립적인 UUID)를 따로 둔다.
 * isDeleted/isSynced/updatedAt은 즐겨찾기와 동일한 offline-first 패턴(FavoriteEntity 참고).
 */
@Entity(tableName = "alarms")
data class AlarmEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val alarmUid: String = java.util.UUID.randomUUID().toString(),
    val hour: Int,
    val minute: Int,
    val repeatDaysMask: Int,
    val channelId: String,
    val channelName: String,
    val sourceType: String, // "terrestrial" | "music"
    val stationCode: String?,
    val imageUrl: String?,
    val enabled: Boolean = true,
    /** 0f(무음)~1f(최대). 알람마다 원하는 소리 크기를 따로 저장한다. */
    val volume: Float = 1f,
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val isSynced: Boolean = false
)
