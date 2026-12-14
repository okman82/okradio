package com.example.broadcast.playback

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.broadcast.R
import com.example.broadcast.data.local.SettingsStore

/**
 * 종료 타이머를 앱 밖(알림창/퀵패널)에서도 확인·조작할 수 있게 해주는 알림.
 * setUsesChronometer + setChronometerCountDown 조합은 안드로이드 시스템이 알아서
 * 1초 단위로 카운트다운 숫자를 갱신해준다 — 앱이 매초 notify()를 다시 호출할 필요가 없다.
 * (삼성 기기의 "실시간 정보" 카드는 OS가 이런 형태의 알림을 자동으로 승격시키는 것이라
 * 100% 동일한 모양을 앱이 강제할 수는 없지만, 표준 카운트다운 알림 형태를 따르면 대부분
 * 기기의 알림창/퀵패널에 뜨고 다수 기종에서 실시간 정보로도 승격된다.)
 */
class SleepTimerNotifier(private val context: Context, private val settingsStore: SettingsStore) {

    private val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    init {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            // IMPORTANCE_LOW는 기종에 따라(삼성 One UI 등) 상태표시줄 아이콘 자체가 안 뜨는 경우가 있다.
            // 소리/진동은 명시적으로 꺼서 DEFAULT로도 조용히 유지한다.
            val channel = NotificationChannel(
                CHANNEL_ID, "종료 타이머", NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                setSound(null, null)
                enableVibration(false)
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun showRunning(remainingSeconds: Long) {
        if (!settingsStore.notificationsEnabled) return
        val endTime = System.currentTimeMillis() + remainingSeconds * 1000L
        val notification = baseBuilder()
            .setContentTitle("종료 타이머 작동 중")
            .setContentText("설정한 시간이 지나면 재생이 자동으로 멈춥니다")
            .setWhen(endTime)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .addAction(0, "일시정지", actionPendingIntent(ACTION_PAUSE))
            .addAction(0, "취소", actionPendingIntent(ACTION_CANCEL))
            .build()
        manager.notify(NOTIFICATION_ID, notification)
    }

    fun showPaused(remainingSeconds: Long) {
        if (!settingsStore.notificationsEnabled) return
        val minutes = remainingSeconds / 60
        val seconds = remainingSeconds % 60
        val notification = baseBuilder()
            .setContentTitle("종료 타이머 일시정지됨")
            .setContentText("%d:%02d 남음".format(minutes, seconds))
            .setUsesChronometer(false)
            .addAction(0, "재개", actionPendingIntent(ACTION_RESUME))
            .addAction(0, "취소", actionPendingIntent(ACTION_CANCEL))
            .build()
        manager.notify(NOTIFICATION_ID, notification)
    }

    fun cancel() {
        manager.cancel(NOTIFICATION_ID)
    }

    private fun baseBuilder() = NotificationCompat.Builder(context, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_timer)
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setSilent(true)
        .setPriority(NotificationCompat.PRIORITY_DEFAULT)

    private fun actionPendingIntent(action: String): PendingIntent {
        val intent = Intent(context, SleepTimerActionReceiver::class.java).setAction(action)
        return PendingIntent.getBroadcast(
            context,
            action.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        const val CHANNEL_ID = "sleep_timer_channel"
        const val NOTIFICATION_ID = 9001
        const val ACTION_CANCEL = "com.example.broadcast.action.SLEEP_TIMER_CANCEL"
        const val ACTION_PAUSE = "com.example.broadcast.action.SLEEP_TIMER_PAUSE"
        const val ACTION_RESUME = "com.example.broadcast.action.SLEEP_TIMER_RESUME"
    }
}
