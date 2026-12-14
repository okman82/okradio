package com.example.broadcast.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 로컬 SSOT(단일 진실 공급원). UI는 이 테이블만 구독한다.
 * isSynced=false 인 로우는 SyncWorker가 Firestore로 아직 반영하지 못한 "펜딩" 변경.
 * isDeleted=true 는 소프트 삭제 — 동기화 완료 후에만 실제로 row가 지워진다.
 * (docs/DATA_SCHEMA.md 참고)
 */
@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val channelId: String,
    val channelName: String,
    val sourceType: String, // "terrestrial" | "music"
    val stationCode: String?,
    val imageUrl: String? = null,
    val description: String? = null,
    val addedAt: Long,
    val updatedAt: Long,
    val isDeleted: Boolean = false,
    val isSynced: Boolean = true
)
