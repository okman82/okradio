package com.example.broadcast.ui.common

/** 썸네일 이미지가 없는 채널(주로 지상파)을 위한 이니셜 뱃지 색상/글자 계산.
 * 채널 목록과 재생화면이 동일한 로직을 공유해 같은 채널은 항상 같은 색으로 보이게 한다. */
object AvatarUtil {

    private val COLORS = intArrayOf(
        0xFFE57373.toInt(), 0xFFF06292.toInt(), 0xFFBA68C8.toInt(), 0xFF9575CD.toInt(),
        0xFF7986CB.toInt(), 0xFF4FC3F7.toInt(), 0xFF4DB6AC.toInt(), 0xFF81C784.toInt(),
        0xFFFFB74D.toInt(), 0xFFA1887F.toInt(), 0xFF90A4AE.toInt(), 0xFFEF5350.toInt()
    )

    fun colorFor(name: String): Int = COLORS[(name.hashCode() and 0x7FFFFFFF) % COLORS.size]

    fun initialFor(name: String): String = name.trim().firstOrNull()?.toString()?.uppercase() ?: "?"
}
