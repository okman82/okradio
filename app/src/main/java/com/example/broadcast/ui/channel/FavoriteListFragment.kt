package com.example.broadcast.ui.channel

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.broadcast.data.model.Channel
import com.example.broadcast.data.model.SourceType
import com.example.broadcast.databinding.FragmentChannelListBinding
import com.example.broadcast.di.ServiceLocator
import com.example.broadcast.ui.player.PlayerActivity
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * 즐겨찾기 탭. ChannelListFragment와 레이아웃/어댑터(ChannelAdapter)는 재사용하지만,
 * 데이터 소스가 Room Flow(FavoriteListViewModel)로 완전히 다르기 때문에 별도 Fragment로 둔다.
 * (약 30줄 수준의 중복은 공통 베이스 클래스로 추상화하기엔 이득이 적다고 판단)
 */
class FavoriteListFragment : Fragment() {

    private var _binding: FragmentChannelListBinding? = null
    private val binding get() = _binding!!

    private val viewModel: FavoriteListViewModel by viewModels {
        FavoriteListViewModelFactory(
            favoriteRepository = ServiceLocator.favoriteRepository(),
            playbackController = ServiceLocator.playbackController
        )
    }

    private lateinit var adapter: ChannelAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentChannelListBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = ChannelAdapter(
            onChannelClick = ::onChannelClick,
            onFavoriteToggle = viewModel::onFavoriteToggle
        )
        binding.channelRecyclerView.layoutManager = LinearLayoutManager(requireContext())
        binding.channelRecyclerView.adapter = adapter
        binding.progressBar.visibility = View.GONE
        binding.retryButton.visibility = View.GONE

        binding.searchInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                viewModel.onSearchQueryChanged(s?.toString().orEmpty())
            }
        })

        observeState()
    }

    private fun onChannelClick(channel: Channel) {
        viewModel.onChannelClick(channel)
        startActivity(PlayerActivity.newIntent(requireContext(), channel))
    }

    private fun observeState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                combine(
                    viewModel.channels,
                    viewModel.failedChannelIds,
                    viewModel.searchQuery
                ) { channels, failedIds, query -> Triple(channels, failedIds, query) }
                    .collect { (channels, failedIds, query) -> render(channels, failedIds, query) }
            }
        }
    }

    private fun render(channels: List<Channel>, failedIds: Set<String>, query: String) {
        val filtered = if (query.isBlank()) {
            channels
        } else {
            channels.filter { it.channelName.contains(query, ignoreCase = true) }
        }

        val isEmpty = channels.isEmpty()
        binding.errorGroup.visibility = if (isEmpty) View.VISIBLE else View.GONE
        binding.channelRecyclerView.visibility = if (isEmpty) View.GONE else View.VISIBLE
        binding.errorMessage.text = "즐겨찾기한 채널이 없습니다"

        // 지상파/음악방송을 섞어서 보여주면 헷갈리므로 다른 탭처럼 그룹 헤더로 구분한다.
        val rows = mutableListOf<ChannelListRow>()
        filtered.filter { it.sourceType == SourceType.TERRESTRIAL }.takeIf { it.isNotEmpty() }?.let {
            rows += ChannelListRow.Header("지상파 라디오")
            rows += it.map { channel -> channel.toRow(failedIds) }
        }
        filtered.filter { it.sourceType == SourceType.MUSIC }.takeIf { it.isNotEmpty() }?.let {
            rows += ChannelListRow.Header("음악방송")
            rows += it.map { channel -> channel.toRow(failedIds) }
        }
        adapter.submitList(rows)
    }

    private fun Channel.toRow(failedIds: Set<String>): ChannelListRow.Item = ChannelListRow.Item(
        ChannelListItem(
            channel = this,
            isFavorite = true,
            isUnderMaintenance = failedIds.contains(channelId)
        )
    )

    override fun onDestroyView() {
        binding.channelRecyclerView.adapter = null
        _binding = null
        super.onDestroyView()
    }

    companion object {
        fun newInstance(): FavoriteListFragment = FavoriteListFragment()
    }
}
