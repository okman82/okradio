package com.example.broadcast.ui.channel

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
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
 * 지상파 탭과 음악방송 탭이 함께 쓰는 단일 Fragment.
 * 어느 탭인지는 newInstance(sourceType)로 전달된 인자로만 구분되고,
 * 실제 데이터 소스 차이는 ChannelListViewModel에 주입되는 ChannelRepository가 흡수한다.
 */
class ChannelListFragment : Fragment() {

    private var _binding: FragmentChannelListBinding? = null
    private val binding get() = _binding!!

    private val sourceType: SourceType by lazy {
        SourceType.valueOf(requireArguments().getString(ARG_SOURCE_TYPE)!!)
    }

    private val viewModel: ChannelListViewModel by viewModels {
        ChannelListViewModelFactory(
            channelRepository = ServiceLocator.channelRepository(sourceType),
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

        binding.retryButton.setOnClickListener { viewModel.loadChannels() }

        binding.searchInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                viewModel.onSearchQueryChanged(s?.toString().orEmpty())
            }
        })

        if (sourceType == SourceType.TERRESTRIAL) {
            setupRegionSpinner()
        }

        observeState()
    }

    private fun setupRegionSpinner() {
        val options = listOf(ALL_REGIONS_LABEL) + REGIONS
        binding.regionSpinner.visibility = View.VISIBLE
        binding.regionSpinner.adapter = ArrayAdapter(
            requireContext(),
            android.R.layout.simple_spinner_item,
            options
        ).apply { setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }

        binding.regionSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                viewModel.onRegionChanged(options[position].takeIf { it != ALL_REGIONS_LABEL })
            }
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
    }

    private fun onChannelClick(channel: Channel) {
        viewModel.onChannelClick(channel)
        startActivity(PlayerActivity.newIntent(requireContext(), channel))
    }

    private fun observeState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                combine(
                    viewModel.uiState,
                    viewModel.favoriteIds,
                    viewModel.failedChannelIds,
                    viewModel.searchQuery,
                    viewModel.selectedRegion
                ) { state, favoriteIds, failedIds, query, region ->
                    Rendered(state, favoriteIds, failedIds, query, region)
                }.collect { render(it) }
            }
        }
    }

    private data class Rendered(
        val state: ChannelListUiState,
        val favoriteIds: Set<String>,
        val failedIds: Set<String>,
        val query: String,
        val region: String?
    )

    private fun render(r: Rendered) {
        binding.progressBar.visibility = if (r.state is ChannelListUiState.Loading) View.VISIBLE else View.GONE
        binding.errorGroup.visibility = if (r.state is ChannelListUiState.Error) View.VISIBLE else View.GONE
        binding.channelRecyclerView.visibility = if (r.state is ChannelListUiState.Success) View.VISIBLE else View.GONE

        when (r.state) {
            is ChannelListUiState.Success -> {
                var filtered = r.state.channels
                if (r.query.isNotBlank()) {
                    filtered = filtered.filter { it.channelName.contains(r.query, ignoreCase = true) }
                }
                if (r.region != null) {
                    filtered = filtered.filter { it.region == r.region }
                }

                val rows = mutableListOf<ChannelListRow>()
                // 지상파(방송사 그룹명이 있는 채널)만 bsod.kr처럼 방송사별 헤더로 묶는다.
                // groupBy는 원본 목록 순서대로 첫 등장 순서를 유지하므로, 카탈로그에 나열한
                // 방송사 우선순위(KBS→MBC→SBS→...)가 그대로 화면 순서가 된다.
                if (sourceType == SourceType.TERRESTRIAL) {
                    val grouped = filtered.groupBy { it.groupName ?: "기타" }
                    for ((groupName, channelsInGroup) in grouped) {
                        rows += ChannelListRow.Header(groupName)
                        rows += channelsInGroup.map { it.toRow(r) }
                    }
                } else {
                    rows += filtered.map { it.toRow(r) }
                }
                adapter.submitList(rows)
            }
            is ChannelListUiState.Error -> {
                binding.errorMessage.text = r.state.message
            }
            ChannelListUiState.Loading -> Unit
        }
    }

    override fun onDestroyView() {
        binding.channelRecyclerView.adapter = null
        _binding = null
        super.onDestroyView()
    }

    private fun Channel.toRow(r: Rendered): ChannelListRow.Item = ChannelListRow.Item(
        ChannelListItem(
            channel = this,
            isFavorite = r.favoriteIds.contains(channelId),
            isUnderMaintenance = r.failedIds.contains(channelId)
        )
    )

    companion object {
        private const val ARG_SOURCE_TYPE = "sourceType"
        private const val ALL_REGIONS_LABEL = "전체"

        // Functions의 terrestrialCatalog.ts REGIONS와 순서·표기를 동일하게 유지해야 한다.
        private val REGIONS = listOf(
            "수도권", "부산·울산·경남", "대구·경북", "광주·전남", "전북",
            "대전·세종·충남", "충북", "강원", "제주"
        )

        fun newInstance(sourceType: SourceType): ChannelListFragment = ChannelListFragment().apply {
            arguments = Bundle().apply { putString(ARG_SOURCE_TYPE, sourceType.name) }
        }
    }
}
