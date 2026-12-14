package com.example.broadcast.ui.main

import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.viewpager2.adapter.FragmentStateAdapter
import com.example.broadcast.data.model.SourceType
import com.example.broadcast.ui.channel.ChannelListFragment
import com.example.broadcast.ui.channel.FavoriteListFragment

/**
 * 지상파 / 음악방송 / 즐겨찾기 3개 탭을 다루는 어댑터.
 * 지상파·음악방송은 동일한 ChannelListFragment를 재사용하고 sourceType 인자만 다르게 준다.
 * 즐겨찾기는 데이터 소스 성격이 달라 별도의 FavoriteListFragment를 쓴다.
 */
class ChannelPagerAdapter(activity: FragmentActivity) : FragmentStateAdapter(activity) {

    override fun getItemCount(): Int = TAB_TITLES.size

    override fun createFragment(position: Int): Fragment = when (position) {
        0 -> ChannelListFragment.newInstance(SourceType.TERRESTRIAL)
        1 -> ChannelListFragment.newInstance(SourceType.MUSIC)
        else -> FavoriteListFragment.newInstance()
    }

    fun titleAt(position: Int): String = TAB_TITLES[position]

    private companion object {
        val TAB_TITLES = listOf("지상파 라디오", "음악방송", "즐겨찾기")
    }
}
