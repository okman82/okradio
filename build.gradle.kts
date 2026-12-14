// 루트 빌드 스크립트: 모듈 간 공유되는 플러그인 버전만 선언하고 실제 적용은 app/build.gradle.kts에서 한다.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.google.services) apply false
}
