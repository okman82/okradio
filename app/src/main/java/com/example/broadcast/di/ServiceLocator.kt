package com.example.broadcast.di

import android.content.Context
import androidx.room.Room
import com.example.broadcast.alarm.AlarmScheduler
import com.example.broadcast.data.local.AlarmDao
import com.example.broadcast.data.local.AppDatabase
import com.example.broadcast.data.local.SettingsStore
import com.example.broadcast.data.model.SourceType
import com.example.broadcast.data.remote.ChannelGatewayService
import com.example.broadcast.data.repository.AlarmRepository
import com.example.broadcast.data.repository.ChannelRepository
import com.example.broadcast.data.repository.ChannelRepositoryImpl
import com.example.broadcast.data.repository.FavoriteRepository
import com.example.broadcast.playback.PlaybackController
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.functions.FirebaseFunctions

/**
 * Hilt 등 DI 프레임워크 없이 의존성을 한 곳에서 조립하는 최소 서비스 로케이터.
 * 포트폴리오 샘플 범위를 벗어나는 DI 보일러플레이트 대신 이 파일 하나로 대체한다.
 * Application.onCreate()에서 반드시 init(this)를 먼저 호출해야 한다.
 */
object ServiceLocator {

    private lateinit var appContext: Context

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    // Cloud Functions 배포 리전(functions/src/gateway/*.ts의 region 옵션)과 반드시 일치해야 한다.
    val functions: FirebaseFunctions by lazy { FirebaseFunctions.getInstance("asia-northeast3") }
    val firestore: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }

    private val database: AppDatabase by lazy {
        Room.databaseBuilder(appContext, AppDatabase::class.java, "broadcast.db")
            .addMigrations(AppDatabase.MIGRATION_1_2)
            // 2->3(알람 테이블 추가) 손수 짠 마이그레이션 SQL이 Room이 기대하는 스키마와 정확히
            // 안 맞으면 DB를 여는 순간 바로 크래시가 난다 — 실제로 알람 저장 시 계속 앱이 죽던
            // 원인이 이것으로 보인다. 개발 중인 로컬 DB라 즐겨찾기/알람이 한 번 날아가더라도
            // 파괴적 마이그레이션으로 안전하게 새로 만드는 게 훨씬 낫다.
            .fallbackToDestructiveMigration()
            .build()
    }

    private val channelGatewayService: ChannelGatewayService by lazy { ChannelGatewayService(functions) }

    val settingsStore: SettingsStore by lazy { SettingsStore(appContext) }
    val alarmScheduler: AlarmScheduler by lazy { AlarmScheduler(appContext) }

    val playbackController: PlaybackController by lazy { PlaybackController(appContext, settingsStore) }

    fun channelRepository(sourceType: SourceType): ChannelRepository =
        ChannelRepositoryImpl(sourceType, channelGatewayService)

    // uid별로 하나만 유지 — 매번 새로 만들면 attachRemoteListener()가 호출될 때마다
    // Firestore snapshot listener가 중복으로 붙어버린다.
    private var cachedFavoriteRepository: FavoriteRepository? = null
    private var cachedFavoriteRepositoryUid: String? = null

    fun favoriteRepository(): FavoriteRepository {
        val uid = FirebaseAuth.getInstance().currentUser?.uid
            ?: error("로그인 후에만 즐겨찾기를 사용할 수 있습니다.")
        if (cachedFavoriteRepositoryUid != uid) {
            cachedFavoriteRepository = FavoriteRepository(database.favoriteDao(), firestore, uid).also {
                it.attachRemoteListener()
            }
            cachedFavoriteRepositoryUid = uid
        }
        return cachedFavoriteRepository!!
    }

    fun alarmDao(): AlarmDao = database.alarmDao()

    private var cachedAlarmRepository: AlarmRepository? = null
    private var cachedAlarmRepositoryUid: String? = null

    fun alarmRepository(): AlarmRepository {
        val uid = FirebaseAuth.getInstance().currentUser?.uid
            ?: error("로그인 후에만 알람을 사용할 수 있습니다.")
        if (cachedAlarmRepositoryUid != uid) {
            cachedAlarmRepository = AlarmRepository(database.alarmDao(), firestore, uid, alarmScheduler).also {
                it.attachRemoteListener()
            }
            cachedAlarmRepositoryUid = uid
        }
        return cachedAlarmRepository!!
    }
}
