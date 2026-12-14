package com.example.broadcast.data.remote

import com.example.broadcast.data.model.Channel
import com.example.broadcast.data.model.SourceType
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.tasks.await

/**
 * Cloud Functions의 getChannelList 게이트웨이 호출 래퍼.
 * 스트림 URL은 포함하지 않는다 — 채널 "발견"과 "재생"을 의도적으로 분리한다.
 * (지상파 API든 inLive든 앱은 이 클라이언트를 통해서만 채널 목록을 얻는다)
 */
class ChannelGatewayService(
    private val functions: FirebaseFunctions
) {
    suspend fun fetchChannels(sourceType: SourceType): List<Channel> {
        val payload = hashMapOf(
            "sourceType" to if (sourceType == SourceType.MUSIC) "music" else "terrestrial"
        )

        val result = functions
            .getHttpsCallable("getChannelList")
            .call(payload)
            .await()

        @Suppress("UNCHECKED_CAST")
        val data = result.data as List<Map<String, Any?>>

        return data.map { item ->
            Channel(
                channelId = item["channelId"] as String,
                channelName = item["channelName"] as String,
                sourceType = sourceType,
                stationCode = item["stationCode"] as? String,
                imageUrl = item["imageUrl"] as? String,
                description = item["description"] as? String,
                groupName = item["groupName"] as? String,
                region = item["region"] as? String
            )
        }
    }
}
