package com.example.broadcast.ui.alarm

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.View
import androidx.appcompat.app.AlertDialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.broadcast.data.local.AlarmEntity
import com.example.broadcast.databinding.ActivityAlarmListBinding
import com.example.broadcast.di.ServiceLocator
import com.example.broadcast.ui.common.ThemedActivity
import kotlinx.coroutines.launch

/** 예약 알람 목록. 지정 시각에 지정 채널이 자동으로 재생되도록 예약/관리한다. */
class AlarmListActivity : ThemedActivity() {

    private lateinit var binding: ActivityAlarmListBinding
    private lateinit var adapter: AlarmAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAlarmListBinding.inflate(layoutInflater)
        setContentView(binding.root)

        adapter = AlarmAdapter(
            onToggle = ::onToggle,
            onClick = { alarm -> startActivity(AlarmEditActivity.newIntent(this, alarm.id)) }
        )
        binding.alarmRecyclerView.layoutManager = LinearLayoutManager(this)
        binding.alarmRecyclerView.adapter = adapter

        binding.addAlarmButton.setOnClickListener {
            startActivity(AlarmEditActivity.newIntent(this, null))
        }
        binding.backButton.setOnClickListener { finish() }

        observeAlarms()
    }

    override fun onResume() {
        super.onResume()
        if (!ServiceLocator.alarmScheduler.hasExactAlarmPermission()) {
            showExactAlarmPermissionDialog()
        }
    }

    private fun showExactAlarmPermissionDialog() {
        AlertDialog.Builder(this)
            .setTitle("알람 권한 필요")
            .setMessage("지정한 시각에 정확히 방송을 재생하려면 '알람 및 리마인더' 권한을 허용해야 합니다.")
            .setPositiveButton("설정으로 이동") { _, _ ->
                startActivity(
                    Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                        data = Uri.parse("package:$packageName")
                    }
                )
            }
            .setNegativeButton("나중에", null)
            .setCancelable(true)
            .show()
    }

    private fun onToggle(alarm: AlarmEntity, enabled: Boolean) {
        lifecycleScope.launch {
            val updated = ServiceLocator.alarmRepository().save(alarm.copy(enabled = enabled))
            if (enabled) {
                ServiceLocator.alarmScheduler.schedule(updated)
            } else {
                ServiceLocator.alarmScheduler.cancel(updated.id)
            }
        }
    }

    private fun observeAlarms() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                ServiceLocator.alarmDao().observeAlarms().collect { alarms ->
                    binding.emptyText.visibility = if (alarms.isEmpty()) View.VISIBLE else View.GONE
                    adapter.submitList(alarms)
                }
            }
        }
    }
}
