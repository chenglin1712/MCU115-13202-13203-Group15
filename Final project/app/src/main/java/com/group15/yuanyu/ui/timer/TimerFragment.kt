package com.group15.yuanyu.ui.timer

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.group15.yuanyu.R
import com.group15.yuanyu.data.model.StudySession
import com.group15.yuanyu.data.model.Tribe
import com.group15.yuanyu.databinding.FragmentTimerBinding
import com.group15.yuanyu.service.StudyTimerService
import com.group15.yuanyu.util.BaseFragment
import java.util.Locale

class TimerFragment : BaseFragment() {
    override val pageName = "計時"

    private var _b: FragmentTimerBinding? = null
    private val b get() = _b!!
    private val minutes = intArrayOf(5, 15, 30)

    /** Broadcast Receiver：接收服務每秒的倒數與結束廣播，更新畫面 */
    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                StudyTimerService.ACTION_TICK -> renderRunning(
                    intent.getIntExtra(StudyTimerService.EXTRA_REMAINING_SEC, 0),
                    intent.getIntExtra(StudyTimerService.EXTRA_TOTAL_SEC, 1),
                )
                StudyTimerService.ACTION_FINISHED -> renderFinished(
                    intent.getStringExtra(StudyTimerService.EXTRA_STATUS) == StudySession.STATUS_DONE,
                )
            }
        }
    }

    private val notifPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) Toast.makeText(requireContext(), R.string.notif_perm_denied, Toast.LENGTH_LONG).show()
        startTimer()
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _b = FragmentTimerBinding.inflate(inflater, container, false)
        return b.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val ctx = requireContext()
        b.spinnerTribe.adapter = ArrayAdapter(ctx, R.layout.item_spinner, Tribe.ALL)
            .also { it.setDropDownViewResource(R.layout.item_spinner_dropdown) }
        b.spinnerDuration.adapter = ArrayAdapter.createFromResource(ctx, R.array.duration_labels, R.layout.item_spinner)
            .also { it.setDropDownViewResource(R.layout.item_spinner_dropdown) }
        b.spinnerDuration.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: android.widget.AdapterView<*>?, v: View?, pos: Int, id: Long) {
                if (!StudyTimerService.running) showTime(minutes[pos] * 60)
            }
            override fun onNothingSelected(p: android.widget.AdapterView<*>?) = Unit
        }

        b.btnStart.setOnClickListener {
            if (Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                startTimer()
            }
        }
        b.btnEnd.setOnClickListener {
            ctx.startService(Intent(ctx, StudyTimerService::class.java).setAction(StudyTimerService.ACTION_STOP))
        }
    }

    private fun startTimer() {
        val ctx = requireContext()
        val tribe = b.spinnerTribe.selectedItem as Tribe
        val total = minutes[b.spinnerDuration.selectedItemPosition] * 60
        val intent = Intent(ctx, StudyTimerService::class.java).apply {
            action = StudyTimerService.ACTION_START
            putExtra(StudyTimerService.EXTRA_TOTAL_SEC, total)
            putExtra(StudyTimerService.EXTRA_TRIBE, tribe.display)
        }
        ContextCompat.startForegroundService(ctx, intent)
        renderRunning(total, total)
    }

    override fun onStart() {
        super.onStart()
        val filter = IntentFilter().apply {
            addAction(StudyTimerService.ACTION_TICK)
            addAction(StudyTimerService.ACTION_FINISHED)
        }
        ContextCompat.registerReceiver(requireContext(), receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        // 回到這頁時，用服務目前的狀態還原畫面
        if (StudyTimerService.running) {
            renderRunning(StudyTimerService.remainingSec, StudyTimerService.totalSec)
        } else {
            setControls(running = false)
        }
    }

    override fun onStop() {
        super.onStop()
        requireContext().unregisterReceiver(receiver)
    }

    private fun setControls(running: Boolean) {
        b.btnStart.isEnabled = !running
        b.btnEnd.isEnabled = running
        b.spinnerTribe.isEnabled = !running
        b.spinnerDuration.isEnabled = !running
    }

    private fun showTime(sec: Int) {
        b.countdown.text = String.format(Locale.US, "%02d:%02d", sec / 60, sec % 60)
    }

    private fun renderRunning(remaining: Int, total: Int) {
        setControls(running = true)
        showTime(remaining)
        // 圓形進度條隨時間轉動（有動畫）
        b.progress.setProgressCompat(if (total > 0) remaining * 1000 / total else 0, true)
        b.timerStatus.text = getString(R.string.timer_running)
    }

    private fun renderFinished(done: Boolean) {
        setControls(running = false)
        b.progress.setProgressCompat(1000, true)
        showTime(minutes[b.spinnerDuration.selectedItemPosition] * 60)
        b.timerStatus.text = getString(if (done) R.string.timer_done else R.string.timer_stopped)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _b = null
    }
}
