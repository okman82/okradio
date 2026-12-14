package com.example.broadcast.ui.channel

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.DrawableCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.example.broadcast.R
import com.example.broadcast.data.model.Channel
import com.example.broadcast.databinding.ItemChannelBinding
import com.example.broadcast.databinding.ItemChannelHeaderBinding
import com.example.broadcast.ui.common.AvatarUtil

data class ChannelListItem(
    val channel: Channel,
    val isFavorite: Boolean,
    val isUnderMaintenance: Boolean = false
)

/** 채널 목록의 한 행. 방송사 그룹 헤더 또는 실제 채널 항목. */
sealed interface ChannelListRow {
    data class Header(val title: String) : ChannelListRow
    data class Item(val listItem: ChannelListItem) : ChannelListRow
}

/**
 * 지상파 탭(방송사별 그룹 헤더 포함)과 음악방송/즐겨찾기 탭(헤더 없이 Item만)이 함께 쓰는 어댑터.
 * 헤더가 필요 없는 화면은 Header 행을 아예 만들지 않으면 된다.
 */
class ChannelAdapter(
    private val onChannelClick: (Channel) -> Unit,
    private val onFavoriteToggle: (Channel, Boolean) -> Unit
) : ListAdapter<ChannelListRow, RecyclerView.ViewHolder>(DIFF_CALLBACK) {

    override fun getItemViewType(position: Int): Int = when (getItem(position)) {
        is ChannelListRow.Header -> VIEW_TYPE_HEADER
        is ChannelListRow.Item -> VIEW_TYPE_ITEM
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == VIEW_TYPE_HEADER) {
            HeaderViewHolder(ItemChannelHeaderBinding.inflate(inflater, parent, false))
        } else {
            ChannelViewHolder(ItemChannelBinding.inflate(inflater, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val row = getItem(position)) {
            is ChannelListRow.Header -> (holder as HeaderViewHolder).bind(row)
            is ChannelListRow.Item -> (holder as ChannelViewHolder).bind(row.listItem)
        }
    }

    inner class HeaderViewHolder(private val binding: ItemChannelHeaderBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(header: ChannelListRow.Header) {
            binding.root.text = header.title
        }
    }

    inner class ChannelViewHolder(private val binding: ItemChannelBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(item: ChannelListItem) {
            binding.channelName.text = item.channel.channelName
            binding.favoriteButton.isSelected = item.isFavorite
            binding.maintenanceBadge.visibility = if (item.isUnderMaintenance) View.VISIBLE else View.GONE

            val imageUrl = item.channel.imageUrl
            if (imageUrl != null) {
                binding.channelThumbnail.visibility = View.VISIBLE
                binding.channelInitial.visibility = View.GONE
                binding.channelThumbnail.load(imageUrl) {
                    placeholder(R.drawable.ic_radio_placeholder)
                    error(R.drawable.ic_radio_placeholder)
                    crossfade(true)
                }
            } else {
                // 썸네일이 없는 지상파 채널은 방송명 첫 글자를 채널마다 고정된 색상의 뱃지로 보여준다.
                binding.channelThumbnail.visibility = View.GONE
                binding.channelInitial.visibility = View.VISIBLE
                binding.channelInitial.text = AvatarUtil.initialFor(item.channel.channelName)
                val badge = ContextCompat.getDrawable(itemView.context, R.drawable.bg_rounded_thumbnail)?.mutate()
                badge?.let { DrawableCompat.setTint(it, AvatarUtil.colorFor(item.channel.channelName)) }
                binding.channelInitial.background = badge
            }

            binding.root.setOnClickListener { onChannelClick(item.channel) }
            binding.favoriteButton.setOnClickListener {
                onFavoriteToggle(item.channel, !item.isFavorite)
            }
        }
    }

    private companion object {
        const val VIEW_TYPE_HEADER = 0
        const val VIEW_TYPE_ITEM = 1

        val DIFF_CALLBACK = object : DiffUtil.ItemCallback<ChannelListRow>() {
            override fun areItemsTheSame(oldItem: ChannelListRow, newItem: ChannelListRow): Boolean {
                if (oldItem is ChannelListRow.Header && newItem is ChannelListRow.Header) {
                    return oldItem.title == newItem.title
                }
                if (oldItem is ChannelListRow.Item && newItem is ChannelListRow.Item) {
                    return oldItem.listItem.channel.channelId == newItem.listItem.channel.channelId
                }
                return false
            }

            override fun areContentsTheSame(oldItem: ChannelListRow, newItem: ChannelListRow) =
                oldItem == newItem
        }
    }
}
