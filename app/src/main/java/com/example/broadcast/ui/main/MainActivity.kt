package com.example.broadcast.ui.main

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.addCallback
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.broadcast.R
import com.example.broadcast.databinding.ActivityMainBinding
import com.example.broadcast.di.ServiceLocator
import com.example.broadcast.playback.PlaybackStatus
import com.example.broadcast.playback.PlaybackUiState
import com.example.broadcast.ui.common.SleepTimerDialog
import com.example.broadcast.ui.common.ThemedActivity
import com.example.broadcast.ui.menu.MenuActivity
import com.example.broadcast.ui.player.PlayerActivity
import com.google.android.material.tabs.TabLayoutMediator
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch

/**
 * ViewPager2 + TabLayout으로 "지상파 라디오" / "음악방송" / "즐겨찾기" 세 탭을 호스팅한다.
 * 실제 재생 제어는 PlaybackController(→ PlaybackService)에 위임하고, 이 화면은 탭 전환만 담당한다.
 *
 * 별도 로그인 화면은 아직 없다(원래 요구사항 범위 밖). FavoriteRepository가 Firestore uid를
 * 필요로 하므로, 탭을 그리기 전에 최소한 익명 로그인이라도 끝내둔다.
 * 실제 서비스라면 이 자리에 이메일/소셜 로그인 화면이 들어가야 한다.
 */
class MainActivity : ThemedActivity() {

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // PlaybackController가 PlaybackService(MediaController)와 실제로 연결되도록 초기화.
        // 이걸 호출하지 않으면 controller가 null인 채로 남아 채널을 눌러도 조용히 아무 반응이 없다.
        ServiceLocator.playbackController.connect()

        applyDisplayFont(binding.toolbarTitle)
        setupSleepTimerMenu()
        setupExitConfirmation()
        setupMiniPlayer()
        ensureSignedIn { setupTabs() }
    }

    /** 어느 탭에 있든 재생 중인 채널이 있으면 하단에 늘 보이는 미니 플레이어.
     * 탭 이동 때문에 재생 상태를 놓치기 쉬웠던 문제를 해결한다. 탭하면 상세(재생)화면으로 이동. */
    private fun setupMiniPlayer() {
        binding.miniPlayer.setOnClickListener {
            val channel = ServiceLocator.playbackController.state.value.channel ?: return@setOnClickListener
            startActivity(PlayerActivity.newIntent(this, channel))
        }
        binding.miniPlayerPlayPause.setOnClickListener {
            val state = ServiceLocator.playbackController.state.value
            val channel = state.channel ?: return@setOnClickListener
            if (state.status == PlaybackStatus.PLAYING) {
                ServiceLocator.playbackController.pause()
            } else {
                ServiceLocator.playbackController.play(channel)
            }
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                ServiceLocator.playbackController.state.collect { renderMiniPlayer(it) }
            }
        }
    }

    private fun renderMiniPlayer(state: PlaybackUiState) {
        val channel = state.channel
        if (channel == null) {
            binding.miniPlayer.visibility = View.GONE
            return
        }
        binding.miniPlayer.visibility = View.VISIBLE
        binding.miniPlayerChannelName.text = channel.channelName
        val isPlaying = state.status == PlaybackStatus.PLAYING
        binding.miniPlayerStatus.text = when (state.status) {
            PlaybackStatus.PLAYING -> "재생 중"
            PlaybackStatus.BUFFERING -> "연결 중"
            PlaybackStatus.ERROR -> "재생 실패"
            else -> "일시정지"
        }
        binding.miniPlayerPlayPause.setImageResource(if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play)
    }

    /** 메인 화면(탭 화면)에서 뒤로가기를 누르면 바로 앱이 꺼졌었다 — 실수로 종료하는 걸 막기 위해
     * 확인 다이얼로그를 한 번 거치게 한다. 다른 화면(재생화면/설정 등)의 뒤로가기는 그대로 둔다. */
    private fun setupExitConfirmation() {
        onBackPressedDispatcher.addCallback(this) {
            AlertDialog.Builder(this@MainActivity)
                .setTitle("앱 종료")
                .setMessage("OK RADIO를 종료하시겠습니까?")
                .setPositiveButton("종료") { _, _ -> finish() }
                .setNegativeButton("취소", null)
                .show()
        }
    }

    /** 목록 화면 상단에 항상 보이는 종료 타이머 아이콘.
     * 상태표시줄/알림창을 확인하기 어려운 사용자도 여기서 바로 타이머 상태를 보고 조작할 수 있다. */
    private fun setupSleepTimerMenu() {
        binding.toolbar.inflateMenu(R.menu.menu_main)
        binding.toolbar.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.action_sleep_timer -> {
                    SleepTimerDialog.show(this, ServiceLocator.playbackController)
                    true
                }
                R.id.action_menu -> {
                    startActivity(Intent(this, MenuActivity::class.java))
                    true
                }
                else -> false
            }
        }

        val timerMenuItem = binding.toolbar.menu.findItem(R.id.action_sleep_timer)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                ServiceLocator.playbackController.sleepTimerRemainingSeconds.collect { remaining ->
                    // 아이콘 기본색은 흰색(툴바가 colorPrimary 배경) — 켜져 있을 땐 배경색과 겹치지 않는
                    // 뚜렷한 색(호박색)으로 바꿔서 "작동 중"이 한눈에 보이게 한다.
                    val tintColor = if (remaining != null) {
                        ContextCompat.getColor(this@MainActivity, R.color.timer_active)
                    } else {
                        ContextCompat.getColor(this@MainActivity, android.R.color.white)
                    }
                    timerMenuItem.icon?.mutate()?.setTint(tintColor)
                }
            }
        }
    }

    private fun ensureSignedIn(onReady: () -> Unit) {
        val auth = FirebaseAuth.getInstance()
        if (auth.currentUser != null) {
            onReady()
            return
        }
        auth.signInAnonymously()
            .addOnSuccessListener { onReady() }
            .addOnFailureListener { /* 포트폴리오 샘플 범위: 실패 시 재시도 UI는 생략 */ }
    }

    private fun setupTabs() {
        val pagerAdapter = ChannelPagerAdapter(this)
        binding.viewPager.adapter = pagerAdapter

        TabLayoutMediator(binding.tabLayout, binding.viewPager) { tab, position ->
            tab.text = pagerAdapter.titleAt(position)
        }.attach()
    }
}
