package com.example.broadcast.ui.common

import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.res.ResourcesCompat
import com.example.broadcast.data.local.ThemeSkin
import com.example.broadcast.di.ServiceLocator

/**
 * 설정 > 테마에서 고른 스킨(네온/스튜디오/포근)을 모든 화면에 일괄 적용하기 위한 공통 베이스.
 * setTheme()은 반드시 super.onCreate() 이전에 호출해야 리소스 해석에 반영된다.
 * 각 화면은 colorPrimary/colorAccent/colorSurface/textColorPrimary 등 테마 속성(?attr/...)을
 * 참조하기만 하면 별도 코드 없이 스킨에 따라 자동으로 색이 바뀐다.
 *
 * 설정 화면에서 스킨을 바꾸고 뒤로 돌아왔을 때, 이미 떠 있던 화면들도(재시작 없이) 새 스킨을
 * 바로 반영하도록 onResume에서 변경 여부를 확인해 필요할 때만 recreate()한다.
 */
abstract class ThemedActivity : AppCompatActivity() {

    private var appliedSkin: ThemeSkin = ServiceLocator.settingsStore.themeSkin

    override fun onCreate(savedInstanceState: Bundle?) {
        appliedSkin = ServiceLocator.settingsStore.themeSkin
        setTheme(appliedSkin.styleResId)
        super.onCreate(savedInstanceState)
    }

    override fun onResume() {
        super.onResume()
        if (ServiceLocator.settingsStore.themeSkin != appliedSkin) {
            recreate()
        }
    }

    /** "OK RADIO" 같은 브랜드 워드마크에 스킨별 디스플레이 폰트를 입힌다.
     * 스킨에 지정된 폰트가 없으면(스튜디오) 기본 서체 그대로 둔다. */
    protected fun applyDisplayFont(textView: TextView) {
        val fontResId = appliedSkin.displayFontResId ?: return
        textView.typeface = ResourcesCompat.getFont(textView.context, fontResId)
    }
}
