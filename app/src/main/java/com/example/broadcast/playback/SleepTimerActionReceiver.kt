package com.example.broadcast.playback

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.broadcast.di.ServiceLocator

/** 종료 타이머 알림의 "취소"/"일시정지"/"재개" 버튼 탭을 PlaybackController로 전달한다. */
class SleepTimerActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Log.d("SleepTimer", "onReceive action=${intent.action}")
        val controller = ServiceLocator.playbackController
        when (intent.action) {
            SleepTimerNotifier.ACTION_CANCEL -> controller.cancelSleepTimer()
            SleepTimerNotifier.ACTION_PAUSE -> controller.pauseSleepTimer()
            SleepTimerNotifier.ACTION_RESUME -> controller.resumeSleepTimer()
            else -> Log.w("SleepTimer", "unrecognized action=${intent.action}")
        }
    }
}
