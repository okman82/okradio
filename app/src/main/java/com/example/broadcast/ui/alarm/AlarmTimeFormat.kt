package com.example.broadcast.ui.alarm

/** 24시간제(hour: 0~23) 값을 "오전/오후 h:mm" 형식으로 표시. 알람 목록/수정 화면이 공유한다. */
fun formatAmPmTime(hour: Int, minute: Int): String {
    val amPm = if (hour < 12) "오전" else "오후"
    val displayHour = when {
        hour == 0 -> 12
        hour > 12 -> hour - 12
        else -> hour
    }
    return "%s %d:%02d".format(amPm, displayHour, minute)
}
