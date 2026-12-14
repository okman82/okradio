package com.example.broadcast.ui.menu

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import com.example.broadcast.R
import com.example.broadcast.databinding.ActivityMenuBinding
import com.example.broadcast.ui.alarm.AlarmListActivity
import com.example.broadcast.ui.common.ThemedActivity
import com.example.broadcast.ui.legal.LegalActivity
import com.example.broadcast.ui.settings.SettingsActivity

/** 알람/설정/카카오톡 공유/약관 등 부가 기능을 모아둔 메뉴 화면. */
class MenuActivity : ThemedActivity() {

    private lateinit var binding: ActivityMenuBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMenuBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.backButton.setOnClickListener { finish() }
        binding.alarmRow.setOnClickListener { startActivity(Intent(this, AlarmListActivity::class.java)) }
        binding.settingsRow.setOnClickListener { startActivity(Intent(this, SettingsActivity::class.java)) }
        binding.kakaoShareRow.setOnClickListener { shareViaKakao() }
        binding.termsRow.setOnClickListener {
            startActivity(LegalActivity.newIntent(this, getString(R.string.terms_title), getString(R.string.terms_body)))
        }
        binding.privacyRow.setOnClickListener {
            startActivity(LegalActivity.newIntent(this, getString(R.string.privacy_title), getString(R.string.privacy_body)))
        }
    }

    private fun shareViaKakao() {
        val shareText = getString(R.string.kakao_share_text)
        val kakaoIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, shareText)
            setPackage("com.kakao.talk")
        }
        try {
            startActivity(kakaoIntent)
        } catch (e: ActivityNotFoundException) {
            // 카카오톡이 없으면 일반 공유 시트로 대체한다.
            val fallback = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, shareText)
            }
            startActivity(Intent.createChooser(fallback, getString(R.string.kakao_share_chooser_title)))
        }
    }
}
