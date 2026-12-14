package com.example.broadcast.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.broadcast.data.local.AlarmEntity
import com.example.broadcast.data.model.Channel
import com.example.broadcast.data.model.SourceType
import com.example.broadcast.ui.alarm.AlarmListActivity
import java.util.Calendar

/**
 * AlarmEntity를 실제 AlarmManager 예약으로 바꾼다.
 *
 * setExactAndAllowWhileIdle() 대신 setAlarmClock()을 쓴다:
 * - "정확한 알람" 권한이 필요 없다(targetSdk 33+에서는 기본적으로 꺼져 있어, 그 권한이 없으면
 *   부정확한 알람으로 조용히 대체되고 배터리 최적화의 영향을 받아 몇 분~몇십 분 밀리거나
 *   아예 안 울릴 수 있다 — "알람이 잘 안 된다"는 문제의 유력한 원인이었다).
 * - 절전 모드(Doze)의 영향을 전혀 받지 않는다. 정확히 그 시각에 울린다.
 * - 알람이 울릴 때 백그라운드에서 화면(AlarmActivity)을 띄우는 것도 안드로이드가 알람시계
 *   앱의 정상 동작으로 명시적으로 허용한다 — setExactAndAllowWhileIdle 폴백은 이 허용이 불확실했다.
 *
 * 반복 요일이 있어도 AlarmManager의 반복 예약 대신 "다음 1회"만 잡고, AlarmReceiver가 울릴 때마다
 * 스스로 다음 회차를 재예약한다.
 */
class AlarmScheduler(private val context: Context) {

    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    /** Android 12+에서는 setAlarmClock()도 이 권한 없이는 SecurityException으로 실패한다. */
    fun hasExactAlarmPermission(): Boolean =
        android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

    fun schedule(alarm: AlarmEntity) {
        if (!alarm.enabled) {
            cancel(alarm.id)
            return
        }
        val triggerAt = nextTriggerTimeMillis(alarm.hour, alarm.minute, alarm.repeatDaysMask)
        Log.d(
            "AlarmDebug",
            "schedule id=${alarm.id} ${alarm.hour}:${alarm.minute} mask=${alarm.repeatDaysMask} -> triggerAt=${java.util.Date(triggerAt)}"
        )
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra(AlarmReceiver.EXTRA_ALARM_ID, alarm.id)
        }
        val operation = PendingIntent.getBroadcast(
            context, alarm.id.toInt(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleAlarmClock(triggerAt, operation)
    }

    fun cancel(alarmId: Long) {
        val intent = Intent(context, AlarmReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context, alarmId.toInt(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pendingIntent)
    }

    /** 스누즈(다시 울림). DB에 저장하지 않는 일회성 재생 요청이라 채널 정보를 Intent에 직접 담는다.
     * volume은 방금 울렸던 알람에서 쓰던 값을 그대로 이어받아 다시 울릴 때도 같은 크기로 재생한다. */
    fun scheduleSnooze(channel: Channel, minutesFromNow: Int, volume: Float = 1f) {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra(AlarmReceiver.EXTRA_CHANNEL_ID, channel.channelId)
            putExtra(AlarmReceiver.EXTRA_CHANNEL_NAME, channel.channelName)
            putExtra(
                AlarmReceiver.EXTRA_SOURCE_TYPE,
                if (channel.sourceType == SourceType.MUSIC) "music" else "terrestrial"
            )
            putExtra(AlarmReceiver.EXTRA_STATION_CODE, channel.stationCode)
            putExtra(AlarmReceiver.EXTRA_IMAGE_URL, channel.imageUrl)
            putExtra(AlarmReceiver.EXTRA_VOLUME, volume)
        }
        val operation = PendingIntent.getBroadcast(
            context, SNOOZE_REQUEST_CODE, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleAlarmClock(System.currentTimeMillis() + minutesFromNow * 60_000L, operation)
    }

    private fun scheduleAlarmClock(triggerAt: Long, operation: PendingIntent) {
        // showIntent: 사용자가 상태표시줄의 알람시계 아이콘을 탭했을 때 열릴 화면(알람 목록).
        val showIntent = PendingIntent.getActivity(
            context, SHOW_INTENT_REQUEST_CODE, Intent(context, AlarmListActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        try {
            alarmManager.setAlarmClock(AlarmManager.AlarmClockInfo(triggerAt, showIntent), operation)
            Log.d("AlarmDebug", "setAlarmClock() 성공")
        } catch (e: Exception) {
            Log.e("AlarmDebug", "setAlarmClock() 실패: ${e.message}", e)
        }
    }

    private fun nextTriggerTimeMillis(hour: Int, minute: Int, repeatDaysMask: Int): Long {
        val now = Calendar.getInstance()
        val candidate = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        if (repeatDaysMask == 0) {
            if (!candidate.after(now)) candidate.add(Calendar.DAY_OF_YEAR, 1)
            return candidate.timeInMillis
        }

        for (offset in 0..7) {
            val dayCandidate = (candidate.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, offset) }
            val dayOfWeek = dayCandidate.get(Calendar.DAY_OF_WEEK)
            val dayEnabled = (repeatDaysMask and (1 shl dayOfWeek)) != 0
            if (dayEnabled && dayCandidate.after(now)) {
                return dayCandidate.timeInMillis
            }
        }
        // 이론상 도달하지 않음(mask != 0이면 7일 안에 반드시 걸림) — 안전망.
        return candidate.apply { add(Calendar.DAY_OF_YEAR, 1) }.timeInMillis
    }

    private companion object {
        const val SNOOZE_REQUEST_CODE = -100
        const val SHOW_INTENT_REQUEST_CODE = -200
    }
}
