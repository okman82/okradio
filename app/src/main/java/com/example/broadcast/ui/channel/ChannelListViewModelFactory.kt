package com.example.broadcast.ui.channel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.broadcast.data.repository.ChannelRepository
import com.example.broadcast.data.repository.FavoriteRepository
import com.example.broadcast.playback.PlaybackController

class ChannelListViewModelFactory(
    private val channelRepository: ChannelRepository,
    private val favoriteRepository: FavoriteRepository,
    private val playbackController: PlaybackController
) : ViewModelProvider.Factory {

    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        @Suppress("UNCHECKED_CAST")
        return ChannelListViewModel(channelRepository, favoriteRepository, playbackController) as T
    }
}
