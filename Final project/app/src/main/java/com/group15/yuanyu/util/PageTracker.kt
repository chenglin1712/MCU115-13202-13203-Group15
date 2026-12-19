package com.group15.yuanyu.util

import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import com.group15.yuanyu.data.db.PageVisitDao

/** 所有頁面 Fragment 的基底：進入（onResume）與離開（onPause）時記錄停留時間 */
abstract class BaseFragment : Fragment() {
    abstract val pageName: String
    private var enterAt = 0L

    override fun onResume() {
        super.onResume()
        enterAt = System.currentTimeMillis()
    }

    override fun onPause() {
        super.onPause()
        val leave = System.currentTimeMillis()
        if (enterAt > 0 && leave - enterAt >= 500) {
            PageVisitDao(requireContext().applicationContext).insert(pageName, enterAt, leave)
        }
        enterAt = 0L
    }

}

/** 邊到邊顯示時，替 View 補上狀態列（與選擇性的底部／鍵盤）內距 */
fun View.applySystemBarPadding(bottom: Boolean = false) {
    ViewCompat.setOnApplyWindowInsetsListener(this) { v, insets ->
        val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
        v.updatePadding(top = bars.top, bottom = if (bottom) bars.bottom else v.paddingBottom)
        insets
    }
}

fun formatDuration(context: android.content.Context, totalSec: Long): String {
    val m = (totalSec / 60).toInt()
    val s = (totalSec % 60).toInt()
    return if (m > 0) context.getString(com.group15.yuanyu.R.string.duration_min_sec, m, s)
    else context.getString(com.group15.yuanyu.R.string.duration_sec, s)
}
