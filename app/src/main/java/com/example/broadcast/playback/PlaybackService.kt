package com.example.broadcast.playback

import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import android.content.Intent
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.example.broadcast.data.model.Channel
import com.example.broadcast.data.model.SourceType
import com.example.broadcast.data.model.StreamType
import com.example.broadcast.data.remote.StreamGatewayService
import com.example.broadcast.di.ServiceLocator
import com.google.common.util.concurrent.ListenableFuture
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.guava.future

/**
 * 앱 프로세스 전체에서 유일한 재생 지점.
 * 단일 ExoPlayer 인스턴스를 소유하며, UI/알림/미디어 버튼은 모두 MediaSession(MediaController)을
 * 통해서만 이 서비스와 통신한다 — 재생 상태와 로직이 한 곳에만 존재하도록 강제한다.
 */
class PlaybackService : MediaSessionService() {

    private lateinit var player: ExoPlayer
    private lateinit var mediaSession: MediaSession
    private lateinit var gateway: StreamGatewayService

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onCreate() {
        super.onCreate()
        // "asia-northeast3"는 functions/src/gateway/*.ts에 설정된 배포 리전과 일치해야 한다.
        gateway = StreamGatewayService(FirebaseFunctions.getInstance("asia-northeast3"))

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        // HLS(m3u8)와 Icecast/Shoutcast(progressive) 스트림 모두 이 한 팩토리로 처리된다.
        // 실제 프로토콜 분기는 MediaItem의 mimeType/URI를 기준으로 ExoPlayer 내부에서 이뤄진다.
        val mediaSourceFactory = DefaultMediaSourceFactory(DefaultDataSource.Factory(this))

        player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(mediaSourceFactory)
            // handleAudioFocus=true : AudioManager를 직접 다루지 않고 ExoPlayer가
            // duck/pause/resume을 자동으로 처리하도록 위임한다 (권장 패턴).
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .build()

        // DefaultMediaNotificationProvider(시스템 재생 알림)와 잠금화면 미디어 컨트롤은
        // 세션이 아니라 Player.getAvailableCommands()를 직접 읽어서 이전/다음 버튼 표시 여부를 정한다.
        // 그래서 MediaSession.Callback.onConnect()에서 커맨드를 빼는 것만으로는 버튼이 안 사라졌다 —
        // 라디오는 재생목록 없이 라이브 스트림 하나뿐이라 아예 플레이어 레벨에서 감춘다.
        mediaSession = MediaSession.Builder(this, RadioForwardingPlayer(player))
            .setCallback(StreamResolvingCallback())
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession = mediaSession

    /** 설정 > 백그라운드 재생이 꺼져 있으면, 앱을 최근 목록에서 지웠을 때 재생도 함께 멈춘다.
     * player를 먼저 멈추면 아래 기본 동작(재생 중이 아니면 서비스 종료)이 자연히 이어진다. */
    override fun onTaskRemoved(rootIntent: Intent?) {
        if (!ServiceLocator.settingsStore.backgroundPlaybackEnabled) {
            player.pause()
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        mediaSession.run {
            player.release()
            release()
        }
        super.onDestroy()
    }

    /**
     * UI는 channelId/sourceType/stationCode만 담긴 "요청용" MediaItem을 넘긴다.
     * 여기서 Cloud Functions 게이트웨이를 호출해 실제 재생 가능한 URL로 치환한 뒤 큐에 넣는다.
     * (Media3가 권장하는 비동기 MediaItem 해석 패턴: MediaSession.Callback.onAddMediaItems)
     */
    private inner class StreamResolvingCallback : MediaSession.Callback {
        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>
        ): ListenableFuture<MutableList<MediaItem>> = serviceScope.future {
            mediaItems.map { resolveMediaItem(it) }.toMutableList()
        }

        private suspend fun resolveMediaItem(requested: MediaItem): MediaItem {
            val extras = requested.mediaMetadata.extras
            val channel = Channel(
                channelId = requested.mediaId,
                channelName = requested.mediaMetadata.title?.toString().orEmpty(),
                sourceType = if (extras?.getString(EXTRA_SOURCE_TYPE) == "music") {
                    SourceType.MUSIC
                } else {
                    SourceType.TERRESTRIAL
                },
                stationCode = extras?.getString(EXTRA_STATION_CODE)
            )

            // 여기서 실패하면(예: TBN처럼 인증서 만료로 Functions가 실제 스트림 URL을 못 구함)
            // ExoPlayer에는 아무 미디어도 전달되지 않아 onPlayerError가 절대 발생하지 않는다.
            // "점검중" 배지가 이 실패 경로에서도 뜨도록 여기서 직접 PlaybackController에 보고한다.
            val resolved = try {
                gateway.resolveStream(channel)
            } catch (e: Exception) {
                ServiceLocator.playbackController.reportResolutionFailure(channel.channelId)
                throw e
            }
            val mimeType = when (resolved.streamType) {
                StreamType.HLS -> "application/x-mpegURL"
                StreamType.ICECAST -> "audio/mpeg"
                StreamType.PLS -> "audio/x-scpls" // Functions에서 사전에 풀어주므로 실제로는 도달하지 않음
                // raw ADTS AAC는 MIME 힌트 없이도 AdtsExtractor가 매직 바이트로 스스로 인식한다.
                StreamType.AAC -> null
            }

            return requested.buildUpon()
                .setUri(resolved.streamUrl)
                .setMimeType(mimeType)
                .build()
        }
    }

    companion object {
        const val EXTRA_SOURCE_TYPE = "sourceType"
        const val EXTRA_STATION_CODE = "stationCode"
    }
}

/** 재생목록 개념이 없는 라이브 라디오 스트림이라 이전/다음 커맨드를 아예 지원하지 않는다고 알린다.
 * 시스템 알림/잠금화면 컨트롤이 이 값을 그대로 읽어서 스킵 버튼 표시 여부를 정한다. */
private class RadioForwardingPlayer(player: Player) : ForwardingPlayer(player) {
    override fun getAvailableCommands(): Player.Commands =
        super.getAvailableCommands().buildUpon()
            .remove(Player.COMMAND_SEEK_TO_NEXT)
            .remove(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
            .remove(Player.COMMAND_SEEK_TO_PREVIOUS)
            .remove(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
            .build()

    override fun isCommandAvailable(command: Int): Boolean = availableCommands.contains(command)
}
