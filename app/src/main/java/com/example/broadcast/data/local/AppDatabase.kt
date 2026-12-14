package com.example.broadcast.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [FavoriteEntity::class, AlarmEntity::class], version = 5, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun favoriteDao(): FavoriteDao
    abstract fun alarmDao(): AlarmDao

    companion object {
        /** 음악방송 즐겨찾기가 지상파처럼 이니셜 뱃지로만 보이던 문제 수정: 썸네일/설명을 저장해두지 않았었다. */
        val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE favorites ADD COLUMN imageUrl TEXT")
                db.execSQL("ALTER TABLE favorites ADD COLUMN description TEXT")
            }
        }

        // 2->3(알람 테이블 추가), 3->4(알람 동기화 컬럼 추가), 4->5(알람별 볼륨 컬럼 추가) 모두 ServiceLocator에서
        // fallbackToDestructiveMigration()으로 처리한다 — 손수 짠 CREATE TABLE/ALTER TABLE이
        // Room이 기대하는 스키마와 완벽히 일치하지 않으면 DB를 여는 순간 크래시가 나는데,
        // 실제로 이게 알람 저장 시 계속 앱이 죽던 원인이었다. 파괴적 마이그레이션으로 로컬
        // 데이터가 날아가도 즐겨찾기/알람 모두 Firestore 동기화로 복구되므로 안전하다.
    }
}
