package com.group15.yuanyu.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.CountDownTimer
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.google.firebase.auth.FirebaseAuth
import com.group15.yuanyu.R
import com.group15.yuanyu.data.db.SessionDao
import com.group15.yuanyu.data.model.StudySession
import com.group15.yuanyu.ui.MainActivity
import java.util.Locale

/**
 * Background Service（前景服務）：執行學習倒數並顯示通知，App 退到背景也不會中斷。
 * 每秒與結束時用 Broadcast 通知學習計時頁（見 TimerFragment 的 BroadcastReceiver）。
 */
class StudyTimerService : Service() {

    companion object {
        const val ACTION_START = "com.group15.yuanyu.action.START"
        const val ACTION_STOP = "com.group15.yuanyu.action.STOP"
        const val ACTION_TICK = "com.group15.yuanyu.action.TICK"
        const val ACTION_FINISHED = "com.group15.yuanyu.action.FINISHED"

        const val EXTRA_TOTAL_SEC = "total_sec"
        const val EXTRA_REMAINING_SEC = "remaining_sec"
        const val EXTRA_TRIBE = "tribe"
        const val EXTRA_STATUS = "status"

        private const val CH_RUNNING = "study_running"
        private const val CH_DONE = "study_done"
        private const val ID_RUNNING = 2001
        private const val ID_DONE = 2002

        // 頁面重新進入時用來還原畫面狀態
        @Volatile var running = false
        @Volatile var remainingSec = 0
        @Volatile var totalSec = 0
    }

    private var timer: CountDownTimer? = null
    private var tribe = ""
    private var startAt = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> start(intent)
            ACTION_STOP -> if (running) finish(StudySession.STATUS_EARLY) else stopSelf()
            else -> stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun start(intent: Intent) {
        createChannels()
        totalSec = intent.getIntExtra(EXTRA_TOTAL_SEC, 5 * 60)
        tribe = intent.getStringExtra(EXTRA_TRIBE).orEmpty()
        // startForegroundService() 之後必須立刻 startForeground()，即使已經在跑也要呼叫
        ServiceCompat.startForeground(
            this, ID_RUNNING, buildRunning(if (running) remainingSec else totalSec),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
        )
        if (running) return
        running = true
        remainingSec = totalSec
        startAt = System.currentTimeMillis()
        broadcastTick()

        timer = object : CountDownTimer(totalSec * 1000L, 1000L) {
            override fun onTick(millisUntilFinished: Long) {
                remainingSec = ((millisUntilFinished + 999) / 1000).toInt()
                notificationManager().notify(ID_RUNNING, buildRunning(remainingSec))
                broadcastTick()
            }

            override fun onFinish() {
                remainingSec = 0
                finish(StudySession.STATUS_DONE)
            }
        }.start()
    }

    private fun finish(status: String) {
        timer?.cancel()
        timer = null
        val endAt = System.currentTimeMillis()
        val uid = try { FirebaseAuth.getInstance().currentUser?.uid } catch (_: Exception) { null }
        val plannedMin = totalSec / 60
        SessionDao(applicationContext).insert(uid, tribe, plannedMin, startAt, endAt, status)
        contentResolver.notifyChange(com.group15.yuanyu.data.provider.StudyRecordProvider.CONTENT_URI, null)
        running = false

        sendBroadcast(Intent(ACTION_FINISHED).setPackage(packageName).putExtra(EXTRA_STATUS, status))
        if (status == StudySession.STATUS_DONE) {
            notificationManager().notify(ID_DONE, buildDone(plannedMin))
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun broadcastTick() {
        sendBroadcast(
            Intent(ACTION_TICK).setPackage(packageName)
                .putExtra(EXTRA_REMAINING_SEC, remainingSec)
                .putExtra(EXTRA_TOTAL_SEC, totalSec),
        )
    }

    private fun notificationManager() = getSystemService(NOTIFICATION_SERVICE) as NotificationManager

    private fun createChannels() {
        val nm = notificationManager()
        nm.createNotificationChannel(
            NotificationChannel(CH_RUNNING, getString(R.string.notif_channel_running), NotificationManager.IMPORTANCE_LOW),
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_DONE, getString(R.string.notif_channel_done), NotificationManager.IMPORTANCE_HIGH),
        )
    }

    private fun openAppIntent() = PendingIntent.getActivity(
        this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun buildRunning(sec: Int): Notification {
        val time = String.format(Locale.US, "%02d:%02d", sec / 60, sec % 60)
        return NotificationCompat.Builder(this, CH_RUNNING)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle(getString(R.string.notif_running_title, tribe))
            .setContentText(getString(R.string.notif_running_text, time))
            .setContentIntent(openAppIntent())
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .build()
    }

    private fun buildDone(min: Int): Notification =
        NotificationCompat.Builder(this, CH_DONE)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle(getString(R.string.notif_done_title))
            .setContentText(getString(R.string.notif_done_text, tribe, min))
            .setContentIntent(openAppIntent())
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

    override fun onDestroy() {
        timer?.cancel()
        running = false
        super.onDestroy()
    }
}
