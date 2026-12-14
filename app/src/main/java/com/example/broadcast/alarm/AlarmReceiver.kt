package com.example.broadcast.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.broadcast.data.local.AlarmEntity
import com.example.broadcast.data.model.Channel
import com.example.broadcast.data.model.SourceType
import com.example.broadcast.di.ServiceLocator
import com.example.broadcast.ui.alarm.AlarmActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * AlarmManager가 예약 시각에 깨우는 지점. 지정 채널 재생을 바로 시작하고,
 * 정지/스누즈 조작을 위한 전체화면 AlarmActivity를 띄운다.
 * EXTRA_ALARM_ID가 있으면 DB에 저장된 정식 알람, 없으면 스누즈(일회성 재생 요청)다.
 */
class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val alarmId = intent.getLongExtra(EXTRA_ALARM_ID, -1L)
        Log.d("AlarmDebug", "onReceive alarmId=$alarmId")
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.Main).launch {
            try {
                var alarmEntity: AlarmEntity? = null
                val channel: Channel
                val volume: Float

                if (alarmId != -1L) {
                    val dao = ServiceLocator.alarmDao()
                    alarmEntity = dao.getById(alarmId)
                    Log.d("AlarmDebug", "loaded alarmEntity=$alarmEntity")
                    if (alarmEntity == null || !alarmEntity.enabled) {
                        Log.w("AlarmDebug", "alarm missing or disabled, aborting")
                        return@launch
                    }
                    channel = alarmEntity.toChannel()
                    volume = alarmEntity.volume
                } else {
                    val channelId = intent.getStringExtra(EXTRA_CHANNEL_ID) ?: return@launch
                    channel = Channel(
                        channelId = channelId,
                        channelName = intent.getStringExtra(EXTRA_CHANNEL_NAME).orEmpty(),
                        sourceType = if (intent.getStringExtra(EXTRA_SOURCE_TYPE) == "music") {
                            SourceType.MUSIC
                        } else {
                            SourceType.TERRESTRIAL
                        },
                        stationCode = intent.getStringExtra(EXTRA_STATION_CODE),
                        imageUrl = intent.getStringExtra(EXTRA_IMAGE_URL)
                    )
                    volume = intent.getFloatExtra(EXTRA_VOLUME, 1f)
                }

                Log.d("AlarmDebug", "connecting + playing channel=${channel.channelId} (${channel.channelName}) volume=$volume")
                ServiceLocator.playbackController.connect {
                    Log.d("AlarmDebug", "connected, calling play()")
                    ServiceLocator.playbackController.play(channel)
                    ServiceLocator.playbackController.setVolume(volume)
                }

                val alarmActivityIntent = Intent(context, AlarmActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    putExtra(AlarmActivity.EXTRA_CHANNEL_ID, channel.channelId)
                    putExtra(AlarmActivity.EXTRA_CHANNEL_NAME, channel.channelName)
                    putExtra(AlarmActivity.EXTRA_SOURCE_TYPE, if (channel.sourceType == SourceType.MUSIC) "music" else "terrestrial")
                    putExtra(AlarmActivity.EXTRA_STATION_CODE, channel.stationCode)
                    putExtra(AlarmActivity.EXTRA_IMAGE_URL, channel.imageUrl)
                    putExtra(AlarmActivity.EXTRA_VOLUME, volume)
                }
                Log.d("AlarmDebug", "starting AlarmActivity")
                context.startActivity(alarmActivityIntent)

                if (alarmEntity != null) {
                    if (alarmEntity.repeatDaysMask != 0) {
                        ServiceLocator.alarmScheduler.schedule(alarmEntity)
                    } else {
                        // 실패해도(예: 아직 로그인 세션 확보 전) 로컬 enabled=false 자체는
                        // dao.update가 아니라 repository.save를 거쳐야 다른 기기에도 반영된다.
                        runCatching { ServiceLocator.alarmRepository().save(alarmEntity.copy(enabled = false)) }
                            .onFailure { ServiceLocator.alarmDao().update(alarmEntity.copy(enabled = false)) }
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val EXTRA_ALARM_ID = "alarmId"
        const val EXTRA_CHANNEL_ID = "channelId"
        const val EXTRA_CHANNEL_NAME = "channelName"
        const val EXTRA_SOURCE_TYPE = "sourceType"
        const val EXTRA_STATION_CODE = "stationCode"
        const val EXTRA_IMAGE_URL = "imageUrl"
        const val EXTRA_VOLUME = "volume"
    }
}

fun AlarmEntity.toChannel(): Channel = Channel(
    channelId = channelId,
    channelName = channelName,
    sourceType = if (sourceType == "music") SourceType.MUSIC else SourceType.TERRESTRIAL,
    stationCode = stationCode,
    imageUrl = imageUrl
)
