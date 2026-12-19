package com.group15.yuanyu.ui.record

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.lifecycle.lifecycleScope
import com.google.firebase.auth.FirebaseAuth
import com.group15.yuanyu.R
import com.group15.yuanyu.data.db.PageVisitDao
import com.group15.yuanyu.data.db.SessionDao
import com.group15.yuanyu.data.model.PageStat
import com.group15.yuanyu.data.model.StudySession
import com.group15.yuanyu.data.provider.StudyRecordProvider
import com.group15.yuanyu.databinding.FragmentRecordBinding
import com.group15.yuanyu.databinding.ItemRecordRowBinding
import com.group15.yuanyu.ui.login.LoginActivity
import com.group15.yuanyu.util.BaseFragment
import com.group15.yuanyu.util.formatDuration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class RecordFragment : BaseFragment() {
    override val pageName = "紀錄"

    private var _b: FragmentRecordBinding? = null
    private val b get() = _b!!
    private val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.TAIWAN)
    private val dateFmt = SimpleDateFormat("M/d", Locale.TAIWAN)

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _b = FragmentRecordBinding.inflate(inflater, container, false)
        return b.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        b.btnFeedback.setOnClickListener { FeedbackDialogFragment().show(childFragmentManager, "feedback") }
        b.btnLogout.setOnClickListener {
            FirebaseAuth.getInstance().signOut()
            startActivity(
                Intent(requireContext(), LoginActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
            )
        }
    }

    override fun onResume() {
        super.onResume()
        load()
    }

    private fun load() {
        val ctx = requireContext().applicationContext
        viewLifecycleOwner.lifecycleScope.launch {
            val (sessions, pages) = withContext(Dispatchers.IO) {
                // Content Provider：透過 ContentResolver 查詢學習紀錄
                val list = ArrayList<StudySession>()
                ctx.contentResolver.query(StudyRecordProvider.CONTENT_URI, null, null, null, "start_at DESC")?.use { c ->
                    while (c.moveToNext() && list.size < 30) list.add(SessionDao.fromCursor(c))
                }
                list to PageVisitDao(ctx).stats()
            }
            if (_b == null) return@launch
            render(sessions, pages)
        }
    }

    private fun render(sessions: List<StudySession>, pages: List<PageStat>) {
        val ctx = requireContext()
        val todayStart = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val todaySec = sessions.filter { it.startAt >= todayStart }.sumOf { (it.endAt - it.startAt) / 1000 }
        b.todayTotal.text = formatDuration(ctx, todaySec)

        fillRows(b.sessionList, sessions.isEmpty(), R.string.no_sessions) { inflater ->
            sessions.map { s ->
                val row = ItemRecordRowBinding.inflate(inflater, b.sessionList, false)
                row.title.text = "${dateFmt.format(Date(s.startAt))}  ${timeFmt.format(Date(s.startAt))} – ${timeFmt.format(Date(s.endAt))}"
                row.sub.text = getString(R.string.session_sub, s.tribe, s.plannedMin)
                val done = s.status == StudySession.STATUS_DONE
                row.trailing.text = getString(if (done) R.string.status_done else R.string.status_early)
                row.trailing.setTextColor(ctx.getColor(if (done) R.color.success_fg else R.color.warning_fg))
                row.root
            }
        }
        fillRows(b.pageList, pages.isEmpty(), R.string.no_pages) { inflater ->
            pages.map { p ->
                val row = ItemRecordRowBinding.inflate(inflater, b.pageList, false)
                row.title.text = p.page
                row.sub.text = getString(R.string.page_sub, p.visits)
                row.trailing.text = formatDuration(ctx, p.totalSec)
                row.trailing.setTextColor(ctx.getColor(R.color.copper_deep))
                row.root
            }
        }
    }

    private fun fillRows(container: LinearLayout, empty: Boolean, emptyRes: Int, build: (LayoutInflater) -> List<View>) {
        container.removeAllViews()
        val inflater = LayoutInflater.from(requireContext())
        if (empty) {
            container.addView(android.widget.TextView(requireContext()).apply {
                setText(emptyRes)
                setTextColor(requireContext().getColor(R.color.slate))
                textSize = 14f
            })
        } else {
            build(inflater).forEach(container::addView)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _b = null
    }
}
