package com.example.broadcast.playback

import android.content.ComponentName
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.widget.Toast
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.broadcast.data.local.SettingsStore
import com.example.broadcast.data.model.Channel
import com.example.broadcast.data.model.SourceType
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

enum class PlaybackStatus { IDLE, BUFFERING, PLAYING, PAUSED, ERROR }

data class PlaybackUiState(
    val channel: Channel? = null,
    val status: PlaybackStatus = PlaybackStatus.IDLE
)

/**
 * ViewModel과 PlaybackService(MediaController) 사이의 유일한 접점.
 * UI/ViewModel은 ExoPlayer나 MediaSession을 절대 직접 참조하지 않는다.
 */
class PlaybackController(private val context: Context, private val settingsStore: SettingsStore) {

    private var controller: MediaController? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state

    // 세션 동안만 유지되는 "재생 실패한 채널" 집합 — 목록 화면의 "점검중" 배지에 사용.
    // 영속화하지 않는다: 방송사 서버가 복구되면 다음 재생 시도에서 자연히 사라져야 하기 때문.
    private val _failedChannelIds = MutableStateFlow<Set<String>>(emptySet())
    val failedChannelIds: StateFlow<Set<String>> = _failedChannelIds

    /**
     * PlaybackService가 호출한다. 인증서 만료 등으로 Cloud Functions의 스트림 URL 해석 자체가
     * 실패하는 경우(TBN 계열 등) ExoPlayer에는 아무 것도 전달되지 않아 onPlayerError가 절대
     * 발생하지 않는다 — 그래서 "점검중" 배지가 영영 안 뜨던 원인이었다. 이 경로를 위해
     * 실패를 직접 보고받는 진입점을 별도로 둔다.
     */
    fun reportResolutionFailure(channelId: String) {
        _failedChannelIds.value = _failedChannelIds.value + channelId
        if (_state.value.channel?.channelId == channelId) {
            _state.value = _state.value.copy(status = PlaybackStatus.ERROR)
        }
    }

    private var sleepTimerJob: Job? = null
    private val sleepTimerNotifier = SleepTimerNotifier(context, settingsStore)

    // 자동 재연결(설정 > 자동 재연결) 카운터. 채널이 바뀌거나 재생에 성공하면 0으로 리셋된다.
    private var reconnectAttempts = 0
    private var reconnectJob: Job? = null

    // null이면 타이머 꺼짐. 켜져 있으면 남은 초를 1초 간격으로 갱신 — 재생화면/알림에서 "남은 시간"을 보여주는 데 쓴다.
    private val _sleepTimerRemainingSeconds = MutableStateFlow<Long?>(null)
    val sleepTimerRemainingSeconds: StateFlow<Long?> = _sleepTimerRemainingSeconds

    private val _sleepTimerPaused = MutableStateFlow(false)
    val sleepTimerPaused: StateFlow<Boolean> = _sleepTimerPaused

    /** [onConnected]는 연결이 이미 돼 있으면 즉시, 아니면 MediaController 연결이 끝난 뒤 호출된다.
     * 알람처럼 connect() 직후 곧바로 play()해야 하는 곳(연결 완료를 기다리지 않으면 조용히 무시됨)에서 필요하다. */
    fun connect(onConnected: () -> Unit = {}) {
        if (controller != null) {
            onConnected()
            return
        }
        val sessionToken = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, sessionToken).buildAsync()
        future.addListener({
            controller = future.get().apply { addListener(playerListener) }
            onConnected()
        }, MoreExecutors.directExecutor())
    }

    fun play(channel: Channel) {
        reconnectAttempts = 0
        reconnectJob?.cancel()
        playInternal(channel)
    }

    /** 자동 재연결 재시도에서 쓴다 — play()와 달리 재시도 카운터를 리셋하지 않는다. */
    private fun playInternal(channel: Channel) {
        if (!settingsStore.mobileDataEnabled && isOnCellularNetwork()) {
            Toast.makeText(context, "모바일 데이터에서는 재생이 꺼져 있어요 (설정에서 변경 가능)", Toast.LENGTH_SHORT).show()
            return
        }

        val extras = Bundle().apply {
            putString(PlaybackService.EXTRA_SOURCE_TYPE, if (channel.sourceType == SourceType.MUSIC) "music" else "terrestrial")
            channel.stationCode?.let { putString(PlaybackService.EXTRA_STATION_CODE, it) }
        }

        val mediaItem = MediaItem.Builder()
            .setMediaId(channel.channelId)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(channel.channelName)
                    .setExtras(extras)
                    .build()
            )
            .build()

        _state.value = PlaybackUiState(channel = channel, status = PlaybackStatus.BUFFERING)
        controller?.apply {
            setMediaItem(mediaItem)
            prepare()
            play()
        }
    }

    private fun isOnCellularNetwork(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val capabilities = cm.getNetworkCapabilities(network) ?: return false
        return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
    }

    fun pause() {
        controller?.pause()
    }

    /** 0f(무음)~1f(최대) 범위의 앱 자체 재생 볼륨. 기기 미디어 볼륨과는 별개다. */
    fun setVolume(volume: Float) {
        controller?.volume = volume.coerceIn(0f, 1f)
    }

    fun getVolume(): Float = controller?.volume ?: 1f

    /** [minutes] 후 자동으로 일시정지한다. PlaybackController가 앱 전역 싱글턴이라
     * 재생화면(Activity)을 닫아도 타이머는 계속 유지된다. */
    fun scheduleSleepTimer(minutes: Int) {
        startSleepCountdown(minutes * 60L)
    }

    private fun startSleepCountdown(totalSeconds: Long) {
        sleepTimerJob?.cancel()
        _sleepTimerPaused.value = false
        sleepTimerNotifier.showRunning(totalSeconds)
        sleepTimerJob = scope.launch {
            var remaining = totalSeconds
            _sleepTimerRemainingSeconds.value = remaining
            while (remaining > 0) {
                delay(1_000L)
                remaining -= 1
                _sleepTimerRemainingSeconds.value = remaining
            }
            pause()
            _sleepTimerRemainingSeconds.value = null
            sleepTimerNotifier.cancel()
        }
    }

    /** 카운트다운만 멈춘다(타이머 자체는 취소되지 않음) — 알림의 "일시정지" 버튼과 연결된다. */
    fun pauseSleepTimer() {
        val remaining = _sleepTimerRemainingSeconds.value
        android.util.Log.d("SleepTimer", "pauseSleepTimer() remaining=$remaining")
        if (remaining == null) return
        sleepTimerJob?.cancel()
        _sleepTimerPaused.value = true
        sleepTimerNotifier.showPaused(remaining)
    }

    /** 일시정지했던 지점부터 카운트다운을 다시 시작한다. */
    fun resumeSleepTimer() {
        val remaining = _sleepTimerRemainingSeconds.value
        android.util.Log.d("SleepTimer", "resumeSleepTimer() paused=${_sleepTimerPaused.value} remaining=$remaining")
        if (!_sleepTimerPaused.value) return
        if (remaining == null) return
        startSleepCountdown(remaining)
    }

    fun cancelSleepTimer() {
        android.util.Log.d("SleepTimer", "cancelSleepTimer()")
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        _sleepTimerPaused.value = false
        _sleepTimerRemainingSeconds.value = null
        sleepTimerNotifier.cancel()
    }

    fun release() {
        controller?.removeListener(playerListener)
        controller = null
        cancelSleepTimer()
    }

    private val playerListener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            val status = when (playbackState) {
                Player.STATE_BUFFERING -> PlaybackStatus.BUFFERING
                Player.STATE_READY -> if (controller?.isPlaying == true) PlaybackStatus.PLAYING else PlaybackStatus.PAUSED
                Player.STATE_ENDED, Player.STATE_IDLE -> PlaybackStatus.IDLE
                else -> _state.value.status
            }
            _state.value = _state.value.copy(status = status)
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.value = _state.value.copy(
                status = if (isPlaying) PlaybackStatus.PLAYING else PlaybackStatus.PAUSED
            )
            if (isPlaying) {
                reconnectAttempts = 0
                _state.value.channel?.channelId?.let { id ->
                    _failedChannelIds.value = _failedChannelIds.value - id
                }
            }
        }

        override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
            _state.value = _state.value.copy(status = PlaybackStatus.ERROR)
            val channel = _state.value.channel

            // 재시도를 다 소진한 뒤에야 배지를 띄우면, 죽은 채널(TBN 등)일 때 연결 타임아웃 x 3회 +
            // 재시도 간격만큼 계속 "점검중" 표시가 안 뜨는 것처럼 보인다 — 첫 실패 즉시 띄우고,
            // 재연결이 백그라운드에서 성공하면 onIsPlayingChanged(true)가 알아서 다시 지운다.
            channel?.channelId?.let { id ->
                _failedChannelIds.value = _failedChannelIds.value + id
            }

            if (settingsStore.autoReconnectEnabled && channel != null && reconnectAttempts < MAX_RECONNECT_ATTEMPTS) {
                reconnectAttempts += 1
                reconnectJob = scope.launch {
                    delay(RECONNECT_DELAY_MS)
                    playInternal(channel)
                }
            }
        }
    }

    private companion object {
        const val MAX_RECONNECT_ATTEMPTS = 3
        const val RECONNECT_DELAY_MS = 3_000L
    }
}
