package com.example.broadcast.ui.settings

import android.os.Bundle
import com.example.broadcast.data.local.SettingsStore
import com.example.broadcast.data.local.ThemeSkin
import com.example.broadcast.databinding.ActivitySettingsBinding
import com.example.broadcast.di.ServiceLocator
import com.example.broadcast.ui.common.ThemedActivity

class SettingsActivity : ThemedActivity() {

    private lateinit var binding: ActivitySettingsBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val settings = ServiceLocator.settingsStore
        binding.backButton.setOnClickListener { finish() }

        binding.notificationsSwitch.isChecked = settings.notificationsEnabled
        binding.notificationsSwitch.setOnCheckedChangeListener { _, checked ->
            settings.notificationsEnabled = checked
        }

        binding.backgroundPlaybackSwitch.isChecked = settings.backgroundPlaybackEnabled
        binding.backgroundPlaybackSwitch.setOnCheckedChangeListener { _, checked ->
            settings.backgroundPlaybackEnabled = checked
        }

        binding.mobileDataSwitch.isChecked = settings.mobileDataEnabled
        binding.mobileDataSwitch.setOnCheckedChangeListener { _, checked ->
            settings.mobileDataEnabled = checked
        }

        binding.autoReconnectSwitch.isChecked = settings.autoReconnectEnabled
        binding.autoReconnectSwitch.setOnCheckedChangeListener { _, checked ->
            settings.autoReconnectEnabled = checked
        }

        setupThemeOptions(settings)
    }

    private fun setupThemeOptions(settings: SettingsStore) {
        val checkedId = when (settings.themeSkin) {
            ThemeSkin.NEON -> binding.themeNeonRadio.id
            ThemeSkin.STUDIO -> binding.themeStudioRadio.id
            ThemeSkin.WARM -> binding.themeWarmRadio.id
        }
        binding.themeRadioGroup.check(checkedId)
        binding.themeRadioGroup.setOnCheckedChangeListener { _, checkedButtonId ->
            val skin = when (checkedButtonId) {
                binding.themeStudioRadio.id -> ThemeSkin.STUDIO
                binding.themeWarmRadio.id -> ThemeSkin.WARM
                else -> ThemeSkin.NEON
            }
            if (skin != settings.themeSkin) {
                settings.themeSkin = skin
                // 지금 화면부터 바로 새 스킨으로 다시 그린다. 다른 화면은 다음에 열 때 새 스킨을 탄다
                // (ThemedActivity.onCreate가 매번 최신 설정을 읽으므로 별도 브로드캐스트가 필요 없다).
                recreate()
            }
        }
    }
}
