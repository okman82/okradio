package com.example.broadcast.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.broadcast.di.ServiceLocator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** 기기가 재부팅되면 AlarmManager에 잡아둔 예약이 전부 사라지므로, 저장된 알람을 다시 건다. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.Main).launch {
            try {
                val alarms = ServiceLocator.alarmDao().observeAlarms().first()
                alarms.filter { it.enabled }.forEach { ServiceLocator.alarmScheduler.schedule(it) }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
