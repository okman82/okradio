package com.example.broadcast.data.remote

import com.example.broadcast.data.model.Channel
import com.example.broadcast.data.model.ResolvedStream
import com.example.broadcast.data.model.SourceType
import com.example.broadcast.data.model.StreamType
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.tasks.await

/**
 * Cloud Functions의 getStreamUrl 게이트웨이 호출 래퍼.
 * 방송사별 파싱 로직은 전혀 알지 못하고, 정규화된 응답만 소비한다.
 */
class StreamGatewayService(
    private val functions: FirebaseFunctions
) {
    suspend fun resolveStream(channel: Channel): ResolvedStream {
        val payload = hashMapOf(
            "channelId" to channel.channelId,
            "sourceType" to if (channel.sourceType == SourceType.TERRESTRIAL) "terrestrial" else "music",
            "stationCode" to channel.stationCode
        )

        val result = functions
            .getHttpsCallable("getStreamUrl")
            .call(payload)
            .await()

        @Suppress("UNCHECKED_CAST")
        val data = result.data as Map<String, Any>

        return ResolvedStream(
            streamUrl = data["streamUrl"] as String,
            streamType = when (data["streamType"] as String) {
                "hls" -> StreamType.HLS
                "icecast" -> StreamType.ICECAST
                "aac" -> StreamType.AAC
                else -> StreamType.PLS
            },
            channelName = data["channelName"] as String
        )
    }
}
