package com.example.broadcast.data.repository

import com.example.broadcast.data.model.Channel
import com.example.broadcast.data.model.SourceType
import com.example.broadcast.data.remote.ChannelGatewayService

/**
 * 두 탭(지상파/음악방송)은 동일한 계약을 쓰고, sourceType 설정값만 다르게 주입된다.
 * (docs/ARCHITECTURE.md 2절 "탭 UI" 참고)
 */
interface ChannelRepository {
    suspend fun fetchChannels(): List<Channel>
}

class ChannelRepositoryImpl(
    private val sourceType: SourceType,
    private val gateway: ChannelGatewayService
) : ChannelRepository {
    override suspend fun fetchChannels(): List<Channel> = gateway.fetchChannels(sourceType)
}
