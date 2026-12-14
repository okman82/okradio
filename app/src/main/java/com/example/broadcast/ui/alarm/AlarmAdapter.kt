package com.example.broadcast.ui.alarm

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.broadcast.data.local.AlarmEntity
import com.example.broadcast.databinding.ItemAlarmBinding
import java.util.Calendar

class AlarmAdapter(
    private val onToggle: (AlarmEntity, Boolean) -> Unit,
    private val onClick: (AlarmEntity) -> Unit
) : ListAdapter<AlarmEntity, AlarmAdapter.ViewHolder>(DIFF) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder =
        ViewHolder(ItemAlarmBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(getItem(position))

    inner class ViewHolder(private val binding: ItemAlarmBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(alarm: AlarmEntity) {
            binding.alarmTime.text = formatAmPmTime(alarm.hour, alarm.minute)
            binding.alarmChannelName.text = alarm.channelName
            binding.alarmRepeatText.text = repeatSummary(alarm.repeatDaysMask)

            // 리스너를 먼저 지우고 값을 설정해야 데이터 갱신 때마다 onToggle이 잘못 재발화되지 않는다.
            binding.alarmSwitch.setOnCheckedChangeListener(null)
            binding.alarmSwitch.isChecked = alarm.enabled
            binding.alarmSwitch.setOnCheckedChangeListener { _, checked -> onToggle(alarm, checked) }

            binding.root.setOnClickListener { onClick(alarm) }
        }

        private fun repeatSummary(mask: Int): String {
            if (mask == 0) return "한 번만"
            val labels = listOf(
                Calendar.SUNDAY to "일", Calendar.MONDAY to "월", Calendar.TUESDAY to "화",
                Calendar.WEDNESDAY to "수", Calendar.THURSDAY to "목", Calendar.FRIDAY to "금", Calendar.SATURDAY to "토"
            )
            return labels.filter { (day, _) -> (mask and (1 shl day)) != 0 }.joinToString(" ") { it.second }
        }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<AlarmEntity>() {
            override fun areItemsTheSame(oldItem: AlarmEntity, newItem: AlarmEntity) = oldItem.id == newItem.id
            override fun areContentsTheSame(oldItem: AlarmEntity, newItem: AlarmEntity) = oldItem == newItem
        }
    }
}
