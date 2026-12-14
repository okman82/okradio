package com.example.broadcast.ui.alarm

import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.SeekBar
import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import com.example.broadcast.data.local.AlarmEntity
import com.example.broadcast.data.model.Channel
import com.example.broadcast.data.model.SourceType
import com.example.broadcast.databinding.ActivityAlarmEditBinding
import com.example.broadcast.di.ServiceLocator
import com.example.broadcast.ui.common.ThemedActivity
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Calendar

/**
 * 알람 추가/수정 화면. 채널은 즐겨찾기한 채널 중에서만 고를 수 있다 — 알람 등록 때마다
 * 전체 카탈로그를 다시 fetch할 필요 없이, 이미 로컬에 있는 즐겨찾기를 그대로 재사용한다.
 */
class AlarmEditActivity : ThemedActivity() {

    private lateinit var binding: ActivityAlarmEditBinding
    private var alarmId: Long? = null
    private var existingAlarm: AlarmEntity? = null
    private var favoriteChannels: List<Channel> = emptyList()
    private var hour = 7
    private var minute = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAlarmEditBinding.inflate(layoutInflater)
        setContentView(binding.root)

        alarmId = intent.getLongExtra(EXTRA_ALARM_ID, -1L).takeIf { it != -1L }

        binding.backButton.setOnClickListener { finish() }
        binding.timeButton.setOnClickListener { showTimePicker() }
        binding.saveButton.setOnClickListener { save() }
        binding.deleteButton.setOnClickListener { delete() }

        updateVolumeLabel(binding.volumeSeekBar.progress)
        binding.volumeSeekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                updateVolumeLabel(progress)
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
        })

        ensureSignedIn { loadFavoritesAndExisting() }
    }

    private fun ensureSignedIn(onReady: () -> Unit) {
        val auth = FirebaseAuth.getInstance()
        if (auth.currentUser != null) {
            onReady()
            return
        }
        auth.signInAnonymously()
            .addOnSuccessListener { onReady() }
            .addOnFailureListener { Toast.makeText(this, "로그인에 실패했습니다", Toast.LENGTH_SHORT).show() }
    }

    private fun loadFavoritesAndExisting() {
        lifecycleScope.launch {
            favoriteChannels = ServiceLocator.favoriteRepository().observeFavorites().first().map { fav ->
                Channel(
                    channelId = fav.channelId,
                    channelName = fav.channelName,
                    sourceType = if (fav.sourceType == "music") SourceType.MUSIC else SourceType.TERRESTRIAL,
                    stationCode = fav.stationCode,
                    imageUrl = fav.imageUrl
                )
            }

            if (favoriteChannels.isEmpty()) {
                Toast.makeText(this@AlarmEditActivity, "즐겨찾기한 채널이 있어야 알람을 만들 수 있어요", Toast.LENGTH_LONG).show()
            }

            binding.channelSpinner.adapter = ArrayAdapter(
                this@AlarmEditActivity,
                android.R.layout.simple_spinner_item,
                favoriteChannels.map { it.channelName }
            ).apply { setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }

            val id = alarmId
            if (id != null) {
                existingAlarm = ServiceLocator.alarmDao().getById(id)
                existingAlarm?.let { bindExisting(it) }
                binding.deleteButton.visibility = View.VISIBLE
                binding.title.text = "알람 수정"
            } else {
                updateTimeLabel()
                binding.deleteButton.visibility = View.GONE
                binding.title.text = "알람 추가"
            }
        }
    }

    private fun bindExisting(alarm: AlarmEntity) {
        hour = alarm.hour
        minute = alarm.minute
        updateTimeLabel()

        binding.monCheck.isChecked = (alarm.repeatDaysMask and (1 shl Calendar.MONDAY)) != 0
        binding.tueCheck.isChecked = (alarm.repeatDaysMask and (1 shl Calendar.TUESDAY)) != 0
        binding.wedCheck.isChecked = (alarm.repeatDaysMask and (1 shl Calendar.WEDNESDAY)) != 0
        binding.thuCheck.isChecked = (alarm.repeatDaysMask and (1 shl Calendar.THURSDAY)) != 0
        binding.friCheck.isChecked = (alarm.repeatDaysMask and (1 shl Calendar.FRIDAY)) != 0
        binding.satCheck.isChecked = (alarm.repeatDaysMask and (1 shl Calendar.SATURDAY)) != 0
        binding.sunCheck.isChecked = (alarm.repeatDaysMask and (1 shl Calendar.SUNDAY)) != 0

        val index = favoriteChannels.indexOfFirst { it.channelId == alarm.channelId }
        if (index >= 0) binding.channelSpinner.setSelection(index)

        val progress = (alarm.volume * 100).toInt().coerceIn(0, 100)
        binding.volumeSeekBar.progress = progress
        updateVolumeLabel(progress)
    }

    private fun updateVolumeLabel(progress: Int) {
        binding.volumeValueText.text = "%d%%".format(progress)
    }

    private fun showTimePicker() {
        // 24시간제(19:30 식)보다 오전/오후 12시간제가 알람 설정 감각에 더 익숙하다 —
        // 기본 시계 앱 알람 설정과 동일한 방식.
        TimePickerDialog(this, { _, h, m ->
            hour = h
            minute = m
            updateTimeLabel()
        }, hour, minute, false).show()
    }

    private fun updateTimeLabel() {
        binding.timeButton.text = formatAmPmTime(hour, minute)
    }

    private fun repeatMask(): Int {
        var mask = 0
        if (binding.monCheck.isChecked) mask = mask or (1 shl Calendar.MONDAY)
        if (binding.tueCheck.isChecked) mask = mask or (1 shl Calendar.TUESDAY)
        if (binding.wedCheck.isChecked) mask = mask or (1 shl Calendar.WEDNESDAY)
        if (binding.thuCheck.isChecked) mask = mask or (1 shl Calendar.THURSDAY)
        if (binding.friCheck.isChecked) mask = mask or (1 shl Calendar.FRIDAY)
        if (binding.satCheck.isChecked) mask = mask or (1 shl Calendar.SATURDAY)
        if (binding.sunCheck.isChecked) mask = mask or (1 shl Calendar.SUNDAY)
        return mask
    }

    private fun save() {
        if (favoriteChannels.isEmpty()) {
            Toast.makeText(this, "즐겨찾기한 채널이 있어야 알람을 만들 수 있어요", Toast.LENGTH_LONG).show()
            return
        }
        val selectedChannel = favoriteChannels[binding.channelSpinner.selectedItemPosition]
        val entity = AlarmEntity(
            id = existingAlarm?.id ?: 0,
            alarmUid = existingAlarm?.alarmUid ?: java.util.UUID.randomUUID().toString(),
            hour = hour,
            minute = minute,
            repeatDaysMask = repeatMask(),
            channelId = selectedChannel.channelId,
            channelName = selectedChannel.channelName,
            sourceType = if (selectedChannel.sourceType == SourceType.MUSIC) "music" else "terrestrial",
            stationCode = selectedChannel.stationCode,
            imageUrl = selectedChannel.imageUrl,
            enabled = true,
            volume = binding.volumeSeekBar.progress / 100f
        )
        lifecycleScope.launch {
            val saved = ServiceLocator.alarmRepository().save(entity)
            ServiceLocator.alarmScheduler.schedule(saved)
            finish()
        }
    }

    private fun delete() {
        val alarm = existingAlarm ?: return
        lifecycleScope.launch {
            ServiceLocator.alarmRepository().delete(alarm)
            ServiceLocator.alarmScheduler.cancel(alarm.id)
            finish()
        }
    }

    companion object {
        private const val EXTRA_ALARM_ID = "alarmId"

        fun newIntent(context: Context, alarmId: Long?): Intent =
            Intent(context, AlarmEditActivity::class.java).apply {
                alarmId?.let { putExtra(EXTRA_ALARM_ID, it) }
            }
    }
}
