package com.example.broadcast.ui.player

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.SeekBar
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.DrawableCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import coil.load
import com.example.broadcast.R
import com.example.broadcast.data.model.Channel
import com.example.broadcast.data.model.SourceType
import com.example.broadcast.databinding.ActivityPlayerBinding
import com.example.broadcast.di.ServiceLocator
import com.example.broadcast.playback.PlaybackStatus
import com.example.broadcast.playback.PlaybackUiState
import com.example.broadcast.ui.common.AvatarUtil
import com.example.broadcast.ui.common.SleepTimerDialog
import com.example.broadcast.ui.common.ThemedActivity
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * 채널 재생화면. 재생/일시정지/정지/볼륨/종료타이머를 제어한다.
 * 실제 재생 로직은 전부 PlaybackController(앱 전역 싱글턴)에 위임한다 — 이 화면을 닫아도
 * 재생과 종료타이머는 계속 유지된다.
 */
class PlayerActivity : ThemedActivity() {

    private lateinit var binding: ActivityPlayerBinding
    private val playbackController get() = ServiceLocator.playbackController
    private val favoriteRepository get() = ServiceLocator.favoriteRepository()
    private lateinit var channel: Channel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPlayerBinding.inflate(layoutInflater)
        setContentView(binding.root)

        channel = channelFromIntent(intent)

        applyDisplayFont(binding.wordmark)
        binding.channelName.text = channel.channelName
        binding.channelDescription.text = channel.description ?: "실시간 라디오 방송"
        bindChannelArt(channel)

        binding.volumeSeekBar.progress = (playbackController.getVolume() * 100).toInt()
        binding.volumeSeekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) playbackController.setVolume(progress / 100f)
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
        })

        binding.playPauseButton.setOnClickListener {
            val state = playbackController.state.value
            val isThisChannelPlaying = state.channel?.channelId == channel.channelId && state.status == PlaybackStatus.PLAYING
            if (isThisChannelPlaying) playbackController.pause() else playbackController.play(channel)
        }

        binding.timerButton.setOnClickListener { SleepTimerDialog.show(this, playbackController) }
        binding.backButton.setOnClickListener { onBackPressedDispatcher.onBackPressed() }
        binding.favoriteButton.setOnClickListener {
            lifecycleScope.launch {
                favoriteRepository.toggleFavorite(channel, !binding.favoriteButton.isSelected)
            }
        }

        observeState()
    }

    private fun bindChannelArt(channel: Channel) {
        val imageUrl = channel.imageUrl
        if (imageUrl != null) {
            binding.channelImage.visibility = View.VISIBLE
            binding.channelInitial.visibility = View.GONE
            binding.channelImage.load(imageUrl) {
                placeholder(R.drawable.ic_radio_placeholder)
                error(R.drawable.ic_radio_placeholder)
                crossfade(true)
            }
        } else {
            // 목록은 좁아서 이니셜만 쓰지만, 여기는 공간이 넉넉해 채널명 전체를 보여준다.
            binding.channelImage.visibility = View.GONE
            binding.channelInitial.visibility = View.VISIBLE
            binding.channelInitial.text = channel.channelName
            val badge = ContextCompat.getDrawable(this, R.drawable.bg_rounded_thumbnail_large)?.mutate()
            badge?.let { DrawableCompat.setTint(it, AvatarUtil.colorFor(channel.channelName)) }
            binding.channelInitial.background = badge
        }
    }

    private fun observeState() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                playbackController.state.collect { render(it) }
            }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                combine(
                    playbackController.sleepTimerRemainingSeconds,
                    playbackController.sleepTimerPaused
                ) { remaining, paused -> remaining to paused }
                    .collect { (remaining, paused) -> renderTimer(remaining, paused) }
            }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                playbackController.failedChannelIds.collect { failedIds ->
                    binding.maintenanceBadge.visibility =
                        if (failedIds.contains(channel.channelId)) View.VISIBLE else View.GONE
                }
            }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                favoriteRepository.observeFavorites().collect { favorites ->
                    binding.favoriteButton.isSelected = favorites.any { it.channelId == channel.channelId }
                }
            }
        }
    }

    private fun renderTimer(remainingSeconds: Long?, isPaused: Boolean) {
        if (remainingSeconds == null) {
            binding.timerStatusText.visibility = View.GONE
            return
        }
        val minutes = remainingSeconds / 60
        val seconds = remainingSeconds % 60
        binding.timerStatusText.visibility = View.VISIBLE
        binding.timerStatusText.text = if (isPaused) {
            "종료 타이머 일시정지됨 (%d:%02d 남음)".format(minutes, seconds)
        } else {
            "종료까지 %d:%02d 남음".format(minutes, seconds)
        }
    }

    private fun render(state: PlaybackUiState) {
        val isThisChannel = state.channel?.channelId == channel.channelId
        val isPlaying = isThisChannel && state.status == PlaybackStatus.PLAYING
        binding.playPauseButton.setImageResource(if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play)
        // ERROR 상태 문구는 별도로 안 띄운다 — maintenanceBadge("점검중")가 같은 정보를
        // 세션과 무관하게(재진입해도) 더 일관되게 보여준다.
        binding.statusText.text = when {
            !isThisChannel -> ""
            state.status == PlaybackStatus.BUFFERING -> "연결 중..."
            else -> ""
        }
    }

    companion object {
        private const val EXTRA_CHANNEL_ID = "channelId"
        private const val EXTRA_CHANNEL_NAME = "channelName"
        private const val EXTRA_SOURCE_TYPE = "sourceType"
        private const val EXTRA_STATION_CODE = "stationCode"
        private const val EXTRA_IMAGE_URL = "imageUrl"
        private const val EXTRA_DESCRIPTION = "description"

        fun newIntent(context: Context, channel: Channel): Intent =
            Intent(context, PlayerActivity::class.java).apply {
                putExtra(EXTRA_CHANNEL_ID, channel.channelId)
                putExtra(EXTRA_CHANNEL_NAME, channel.channelName)
                putExtra(EXTRA_SOURCE_TYPE, channel.sourceType.name)
                putExtra(EXTRA_STATION_CODE, channel.stationCode)
                putExtra(EXTRA_IMAGE_URL, channel.imageUrl)
                putExtra(EXTRA_DESCRIPTION, channel.description)
            }

        private fun channelFromIntent(intent: Intent): Channel = Channel(
            channelId = intent.getStringExtra(EXTRA_CHANNEL_ID).orEmpty(),
            channelName = intent.getStringExtra(EXTRA_CHANNEL_NAME).orEmpty(),
            sourceType = SourceType.valueOf(intent.getStringExtra(EXTRA_SOURCE_TYPE) ?: SourceType.TERRESTRIAL.name),
            stationCode = intent.getStringExtra(EXTRA_STATION_CODE),
            imageUrl = intent.getStringExtra(EXTRA_IMAGE_URL),
            description = intent.getStringExtra(EXTRA_DESCRIPTION)
        )
    }
}
