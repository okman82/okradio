package com.example.broadcast.ui.alarm

import android.app.KeyguardManager
import android.content.Context
import android.os.Bundle
import com.example.broadcast.data.model.Channel
import com.example.broadcast.data.model.SourceType
import com.example.broadcast.databinding.ActivityAlarmBinding
import com.example.broadcast.di.ServiceLocator
import com.example.broadcast.ui.common.ThemedActivity

/**
 * 알람이 울릴 때 뜨는 전체화면. AlarmReceiver가 이미 재생을 시작해둔 상태로 이 화면을 띄운다.
 * 잠금화면 위에도 뜨도록 요청한다 — 노년층 등 알림창을 못 볼 수 있는 사용자도 놓치지 않게.
 */
class AlarmActivity : ThemedActivity() {

    private lateinit var binding: ActivityAlarmBinding
    private lateinit var channel: Channel
    private var volume: Float = 1f

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        (getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager).requestDismissKeyguard(this, null)

        binding = ActivityAlarmBinding.inflate(layoutInflater)
        setContentView(binding.root)

        channel = Channel(
            channelId = intent.getStringExtra(EXTRA_CHANNEL_ID).orEmpty(),
            channelName = intent.getStringExtra(EXTRA_CHANNEL_NAME).orEmpty(),
            sourceType = if (intent.getStringExtra(EXTRA_SOURCE_TYPE) == "music") SourceType.MUSIC else SourceType.TERRESTRIAL,
            stationCode = intent.getStringExtra(EXTRA_STATION_CODE),
            imageUrl = intent.getStringExtra(EXTRA_IMAGE_URL)
        )
        volume = intent.getFloatExtra(EXTRA_VOLUME, 1f)
        binding.alarmChannelName.text = channel.channelName

        binding.stopButton.setOnClickListener {
            ServiceLocator.playbackController.pause()
            finish()
        }
        binding.snoozeButton.setOnClickListener {
            ServiceLocator.playbackController.pause()
            ServiceLocator.alarmScheduler.scheduleSnooze(channel, SNOOZE_MINUTES, volume)
            finish()
        }
    }

    companion object {
        const val EXTRA_CHANNEL_ID = "channelId"
        const val EXTRA_CHANNEL_NAME = "channelName"
        const val EXTRA_SOURCE_TYPE = "sourceType"
        const val EXTRA_STATION_CODE = "stationCode"
        const val EXTRA_IMAGE_URL = "imageUrl"
        const val EXTRA_VOLUME = "volume"
        private const val SNOOZE_MINUTES = 10
    }
}
