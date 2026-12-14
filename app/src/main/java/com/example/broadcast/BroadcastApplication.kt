package com.example.broadcast

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import com.example.broadcast.di.ServiceLocator

class BroadcastApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        ServiceLocator.init(this)

        // 테마 스킨(네온/스튜디오/포근)은 시스템 야간 모드와 무관하게 고정된 배색이어야 한다.
        // AppCompatDelegate의 기본값(시스템 설정 따라가기)을 그대로 두면, 커스텀 색은 안 바뀌어도
        // AppCompat/MaterialComponents 라이브러리 내부 리소스(리플, 컨트롤 상태 등)의 -night
        // 대체 리소스가 시스템 야간 모드를 따라가며 몰래 바뀌어 글자/아이콘이 다시 안 보이게 될 수 있다.
        // 명시적으로 항상 라이트(비야간) 모드로 고정해 스킨의 색이 항상 예측 가능하게 유지되게 한다.
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
    }
}
