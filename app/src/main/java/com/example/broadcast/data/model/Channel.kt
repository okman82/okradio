package com.example.broadcast.data.model

enum class SourceType { TERRESTRIAL, MUSIC }

data class Channel(
    val channelId: String,
    val channelName: String,
    val sourceType: SourceType,
    val stationCode: String? = null, // sourceType == TERRESTRIAL 일 때만 사용 (예: "kbs", "mbc")
    val imageUrl: String? = null, // 음악방송만 실제 썸네일 제공, 지상파는 항상 null(플레이스홀더 처리)
    val description: String? = null,
    val groupName: String? = null, // 지상파만 방송사 그룹명(예: "KBS") 제공, 음악방송은 항상 null
    val region: String? = null // 지상파만 9개 권역 중 하나 제공, 음악방송은 항상 null
)

enum class StreamType { HLS, ICECAST, PLS, AAC }

data class ResolvedStream(
    val streamUrl: String,
    val streamType: StreamType,
    val channelName: String
)
