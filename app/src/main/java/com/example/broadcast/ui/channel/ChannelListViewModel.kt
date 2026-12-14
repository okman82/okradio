package com.example.broadcast.ui.channel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.broadcast.data.model.Channel
import com.example.broadcast.data.repository.ChannelRepository
import com.example.broadcast.data.repository.FavoriteRepository
import com.example.broadcast.playback.PlaybackController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ChannelListUiState {
    object Loading : ChannelListUiState
    data class Success(val channels: List<Channel>, val favoriteIds: Set<String>) : ChannelListUiState
    data class Error(val message: String) : ChannelListUiState
}

/**
 * 지상파/음악방송 두 탭이 공유하는 단일 ViewModel 계약.
 * 어느 탭인지는 생성 시 주입되는 ChannelRepository(sourceType 설정값)로만 구분된다.
 */
class ChannelListViewModel(
    private val channelRepository: ChannelRepository,
    private val favoriteRepository: FavoriteRepository,
    private val playbackController: PlaybackController
) : ViewModel() {

    private val _uiState = MutableStateFlow<ChannelListUiState>(ChannelListUiState.Loading)

    val uiState: StateFlow<ChannelListUiState> = _uiState

    val favoriteIds: StateFlow<Set<String>> = favoriteRepository.observeFavorites()
        .map { favorites -> favorites.map { it.channelId }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    /** 방송사명 검색어. 실제 필터링은 화면(Fragment)에서 원본 목록과 결합해 수행한다. */
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery

    /** null이면 "전체"(필터 없음). 지상파 탭에서만 의미가 있다 — 음악방송/즐겨찾기는 항상 null로 둔다. */
    private val _selectedRegion = MutableStateFlow<String?>(null)
    val selectedRegion: StateFlow<String?> = _selectedRegion

    val failedChannelIds: StateFlow<Set<String>> = playbackController.failedChannelIds

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
    }

    fun onRegionChanged(region: String?) {
        _selectedRegion.value = region
    }

    init {
        loadChannels()
    }

    fun loadChannels() {
        viewModelScope.launch {
            _uiState.value = ChannelListUiState.Loading
            runCatching { channelRepository.fetchChannels() }
                .onSuccess { channels ->
                    _uiState.value = ChannelListUiState.Success(channels, favoriteIds.value)
                }
                .onFailure { error ->
                    _uiState.value = ChannelListUiState.Error(error.message ?: "채널 목록을 불러오지 못했습니다.")
                }
        }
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
