package com.example.broadcast.ui.common

import android.content.Context
import android.text.InputType
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import com.example.broadcast.playback.PlaybackController

/**
 * 종료 타이머 설정 다이얼로그. 재생화면과 메인 화면(목록 상단 시계 아이콘) 양쪽에서 동일하게 쓴다 —
 * PlaybackController가 앱 전역 싱글턴이라 어느 화면에서 열어도 항상 같은 타이머를 보여주고 조작한다.
 */
object SleepTimerDialog {

    fun show(context: Context, playbackController: PlaybackController) {
        val remaining = playbackController.sleepTimerRemainingSeconds.value
        if (remaining == null) {
            showPresetPicker(context, playbackController)
        } else {
            showRunningOptions(context, playbackController, remaining)
        }
    }

    private fun showRunningOptions(context: Context, playbackController: PlaybackController, remainingSeconds: Long) {
        val paused = playbackController.sleepTimerPaused.value
        val minutes = remainingSeconds / 60
        val seconds = remainingSeconds % 60
        val status = "%d:%02d 남음".format(minutes, seconds)
        val options = if (paused) {
            arrayOf("재개", "시간 변경", "타이머 끄기")
        } else {
            arrayOf("일시정지", "시간 변경", "타이머 끄기")
        }
        AlertDialog.Builder(context)
            .setTitle(if (paused) "종료 타이머 일시정지됨 ($status)" else "종료 타이머 작동 중 ($status)")
            .setItems(options) { _, which ->
                when (options[which]) {
                    "재개" -> playbackController.resumeSleepTimer()
                    "일시정지" -> playbackController.pauseSleepTimer()
                    "시간 변경" -> showPresetPicker(context, playbackController)
                    "타이머 끄기" -> playbackController.cancelSleepTimer()
                }
            }
            .show()
    }

    private fun showPresetPicker(context: Context, playbackController: PlaybackController) {
        val options = arrayOf("15분 후 정지", "30분 후 정지", "60분 후 정지", "90분 후 정지", "직접 입력")
        AlertDialog.Builder(context)
            .setTitle("종료 타이머")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> playbackController.scheduleSleepTimer(15)
                    1 -> playbackController.scheduleSleepTimer(30)
                    2 -> playbackController.scheduleSleepTimer(60)
                    3 -> playbackController.scheduleSleepTimer(90)
                    4 -> showCustomInput(context, playbackController)
                }
            }
            .show()
    }

    private fun showCustomInput(context: Context, playbackController: PlaybackController) {
        val density = context.resources.displayMetrics.density
        val horizontalPadding = (20 * density).toInt()
        val input = EditText(context).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            hint = "분 단위로 입력 (예: 45)"
        }
        val container = FrameLayout(context).apply {
            setPadding(horizontalPadding, horizontalPadding / 2, horizontalPadding, 0)
            addView(
                input,
                FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            )
        }
        AlertDialog.Builder(context)
            .setTitle("몇 분 후에 정지할까요?")
            .setView(container)
            .setPositiveButton("설정") { _, _ ->
                val minutes = input.text.toString().toIntOrNull()
                if (minutes != null && minutes in 1..999) {
                    playbackController.scheduleSleepTimer(minutes)
                } else {
                    Toast.makeText(context, "1~999 사이의 숫자를 입력해주세요", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("취소", null)
            .show()
    }
}
