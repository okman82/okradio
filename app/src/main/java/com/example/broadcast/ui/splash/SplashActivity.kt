package com.example.broadcast.ui.splash

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.broadcast.databinding.ActivitySplashBinding
import com.example.broadcast.ui.main.MainActivity
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 런처 화면. 로그인 화면은 없다(MainActivity가 기존처럼 익명 로그인을 자동 처리한다) —
 * 3초 노출 후 바로 메인 화면으로 넘어간다.
 */
class SplashActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val binding = ActivitySplashBinding.inflate(layoutInflater)
        setContentView(binding.root)

        lifecycleScope.launch {
            delay(SPLASH_DURATION_MS)
            startActivity(Intent(this@SplashActivity, MainActivity::class.java))
            finish()
        }
    }

    private companion object {
        const val SPLASH_DURATION_MS = 3000L
    }
}
