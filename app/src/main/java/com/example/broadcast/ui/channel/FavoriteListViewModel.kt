package com.example.broadcast.ui.channel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.broadcast.data.local.FavoriteEntity
import com.example.broadcast.data.model.Channel
import com.example.broadcast.data.model.SourceType
import com.example.broadcast.data.repository.FavoriteRepository
import com.example.broadcast.playback.PlaybackController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * 즐겨찾기 탭 전용 ViewModel.
 * 지상파/음악방송 탭(ChannelListViewModel)과 달리 Cloud Functions를 pull로 fetch하지 않고
 * Room의 Flow를 그대로 구독하는 실시간 목록이라 별도 ViewModel로 분리했다.
 */
class FavoriteListViewModel(
    private val favoriteRepository: FavoriteRepository,
    private val playbackController: PlaybackController
) : ViewModel() {

    val channels: StateFlow<List<Channel>> = favoriteRepository.observeFavorites()
        .map { favorites -> favorites.map { it.toChannel() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery

    val failedChannelIds: StateFlow<Set<String>> = playbackController.failedChannelIds

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
    }

    fun onChannelClick(channel: Channel) {
        playbackController.play(channel)
    }

    fun onFavoriteToggle(channel: Channel, isFavorite: Boolean) {
        viewModelScope.launch {
            favoriteRepository.toggleFavorite(channel, isFavorite)
        }
    }
}

private fun FavoriteEntity.toChannel(): Channel = Channel(
    channelId = channelId,
    channelName = channelName,
    sourceType = if (sourceType == "music") SourceType.MUSIC else SourceType.TERRESTRIAL,
    stationCode = stationCode,
    imageUrl = imageUrl,
    description = description
)

class FavoriteListViewModelFactory(
    private val favoriteRepository: FavoriteRepository,
    private val playbackController: PlaybackController
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        @Suppress("UNCHECKED_CAST")
        return FavoriteListViewModel(favoriteRepository, playbackController) as T
    }
}
