package com.group15.yuanyu.ui.search

import android.content.Context
import android.content.res.ColorStateList
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.group15.yuanyu.R
import com.group15.yuanyu.data.BrowseOutcome
import com.group15.yuanyu.data.DictionaryRepository
import com.group15.yuanyu.data.SearchOutcome
import com.group15.yuanyu.data.db.FavoriteDao
import com.group15.yuanyu.data.model.Tribe
import com.group15.yuanyu.data.model.WordItem
import com.group15.yuanyu.databinding.FragmentSearchBinding
import com.group15.yuanyu.util.BaseFragment
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** 查詞頁：預設列出該族語全部單字（捲動載入、字母篩選）；輸入關鍵字按搜尋才改顯示搜尋結果 */
class SearchFragment : BaseFragment() {
    override val pageName = "查詞"

    private enum class Mode { BROWSE, SEARCH }

    private var _b: FragmentSearchBinding? = null
    private val b get() = _b!!
    private lateinit var repo: DictionaryRepository
    private lateinit var favorites: FavoriteDao
    private lateinit var adapter: WordAdapter
    private var job: Job? = null

    private var mode = Mode.BROWSE
    private var selectedTribe = Tribe.ALL.first()
    private var selectedLetter: String? = null

    // 列表模式的分頁狀態
    private val loaded = ArrayList<WordItem>()
    private var total = 0
    private var loading = false
    private var generation = 0 // 每次重新載入就 +1，舊請求回來時比對，避免蓋掉新結果

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _b = FragmentSearchBinding.inflate(inflater, container, false)
        return b.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val ctx = requireContext().applicationContext
        repo = DictionaryRepository(ctx)
        favorites = FavoriteDao(ctx)

        Tribe.ALL.forEachIndexed { i, t ->
            val chip = newChip(t.display, t == selectedTribe)
            chip.setOnCheckedChangeListener { _, checked ->
                if (!checked) return@setOnCheckedChangeListener
                selectedTribe = t
                selectedLetter = null
                styleChips(b.tribeChips)
                if (mode == Mode.SEARCH && keyword().isNotEmpty()) doSearch() else reloadBrowse()
            }
            b.tribeChips.addView(chip)
        }
        styleChips(b.tribeChips)

        adapter = WordAdapter(WordAdapter.Mode.SEARCH) { w -> toggleFavorite(w) }
        val lm = LinearLayoutManager(requireContext())
        b.results.layoutManager = lm
        b.results.adapter = adapter
        b.results.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(rv: RecyclerView, dx: Int, dy: Int) {
                if (dy <= 0 || mode != Mode.BROWSE || loading || loaded.size >= total) return
                if (lm.findLastVisibleItemPosition() >= adapter.itemCount - 10) loadPage(loaded.size)
            }
        })

        b.btnSearch.setOnClickListener { doSearch() }
        b.keyword.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) { doSearch(); true } else false
        }
        // 清除文字（含按清除鈕）→ 回到全部單字列表
        b.keyword.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) = Unit
            override fun onTextChanged(s: CharSequence?, st: Int, b4: Int, c: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                if (s.isNullOrEmpty() && mode == Mode.SEARCH) reloadBrowse()
            }
        })

        reloadBrowse()
    }

    /** 切分頁再回來時，輸入框的文字會被還原；有關鍵字就回到搜尋結果，讓畫面前後一致 */
    override fun onViewStateRestored(savedInstanceState: Bundle?) {
        super.onViewStateRestored(savedInstanceState)
        if (keyword().isNotEmpty()) doSearch()
    }

    private fun keyword() = b.keyword.text?.toString()?.trim().orEmpty()

    private fun newChip(label: String, checked: Boolean, small: Boolean = false) = Chip(requireContext()).apply {
        id = View.generateViewId()
        text = label
        isCheckable = true
        isChecked = checked
        isCheckedIconVisible = false
        chipStrokeWidth = 3f
        if (small) {
            textSize = 13f
            chipMinHeight = resources.displayMetrics.density * 32f
        }
    }

    /** 被選取的晶片用深銅底白字，其餘白底墨字 */
    private fun styleChips(group: ChipGroup) {
        for (i in 0 until group.childCount) {
            val chip = group.getChildAt(i) as Chip
            val on = chip.isChecked
            chip.chipBackgroundColor = ColorStateList.valueOf(resources.getColor(if (on) R.color.copper_deep else R.color.surface, null))
            chip.setTextColor(resources.getColor(if (on) R.color.white else R.color.ink, null))
            chip.chipStrokeColor = ColorStateList.valueOf(resources.getColor(if (on) R.color.copper_deep else R.color.rule, null))
        }
    }

    /** 字母列：「全部」＋ 後端回傳的可用首字母 */
    private fun buildLetterChips(letters: List<String>) {
        if (b.letterChips.childCount == letters.size + 1) return
        b.letterChips.removeAllViews()
        val all = listOf<String?>(null) + letters
        all.forEach { letter ->
            val chip = newChip(letter ?: getString(R.string.letter_all), letter == selectedLetter, small = true)
            chip.setOnCheckedChangeListener { _, checked ->
                if (!checked) return@setOnCheckedChangeListener
                selectedLetter = letter
                styleChips(b.letterChips)
                reloadBrowse()
            }
            b.letterChips.addView(chip)
        }
        styleChips(b.letterChips)
    }

    private fun setLettersEnabled(enabled: Boolean) {
        b.letterScroll.alpha = if (enabled) 1f else 0.4f
        for (i in 0 until b.letterChips.childCount) b.letterChips.getChildAt(i).isEnabled = enabled
    }

    override fun onResume() {
        super.onResume()
        // 從收藏頁回來時，愛心狀態可能變了
        adapter.favoriteIds = favorites.ids()
        adapter.notifyDataSetChanged()
    }

    private fun toggleFavorite(w: WordItem) {
        if (w.wordId in adapter.favoriteIds) favorites.remove(w.wordId) else favorites.add(w)
        adapter.favoriteIds = favorites.ids()
        adapter.notifyItemChanged(adapter.currentList.indexOfFirst { it.wordId == w.wordId })
    }

    // ---------- 列表模式 ----------

    private fun reloadBrowse() {
        mode = Mode.BROWSE
        setLettersEnabled(true)
        job?.cancel()
        generation++
        loaded.clear()
        total = 0
        loading = false
        adapter.submitList(emptyList())
        b.status.text = getString(R.string.search_loading)
        loadPage(0)
    }

    private fun loadPage(offset: Int) {
        val gen = generation
        loading = true
        b.loadingMore.visibility = View.VISIBLE
        val tribe = selectedTribe
        val letter = selectedLetter
        job = viewLifecycleOwner.lifecycleScope.launch {
            val r = repo.browse(tribe, letter, offset)
            if (gen != generation || _b == null) return@launch
            loading = false
            b.loadingMore.visibility = View.GONE
            when (r) {
                is BrowseOutcome.Page -> {
                    total = r.page.total
                    loaded.addAll(r.page.items)
                    adapter.favoriteIds = favorites.ids()
                    val first = offset == 0
                    adapter.submitList(ArrayList(loaded)) { if (first) b.results.scheduleLayoutAnimation() }
                    if (r.page.letters.isNotEmpty()) buildLetterChips(r.page.letters)
                    val head = if (letter == null) getString(R.string.browse_total, tribe.display, total)
                    else getString(R.string.browse_total_letter, tribe.display, letter, total)
                    b.status.text = when {
                        total == 0 -> getString(R.string.browse_empty)
                        r.fromCache -> getString(R.string.search_offline_cached) + "　" + head
                        else -> head
                    }
                }
                BrowseOutcome.OfflineNoCache -> b.status.text = getString(R.string.search_offline_none)
                is BrowseOutcome.Failed -> b.status.text = getString(R.string.search_failed)
            }
        }
    }

    // ---------- 搜尋模式 ----------

    private fun doSearch() {
        val keyword = keyword()
        if (keyword.isEmpty()) {
            if (mode == Mode.SEARCH) reloadBrowse()
            return
        }
        (requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
            .hideSoftInputFromWindow(b.keyword.windowToken, 0)

        mode = Mode.SEARCH
        setLettersEnabled(false)
        job?.cancel()
        generation++
        val gen = generation
        loaded.clear()
        loading = false
        b.loadingMore.visibility = View.GONE
        b.status.text = getString(R.string.search_loading)
        job = viewLifecycleOwner.lifecycleScope.launch {
            when (val r = repo.search(selectedTribe, keyword)) {
                is SearchOutcome.Online -> if (gen == generation) showSearch(r.items, null)
                is SearchOutcome.Cached -> if (gen == generation) showSearch(r.items, getString(R.string.search_offline_cached))
                SearchOutcome.OfflineNoCache -> if (gen == generation) { showSearch(emptyList(), null); b.status.text = getString(R.string.search_offline_none) }
                is SearchOutcome.Failed -> if (gen == generation) { showSearch(emptyList(), null); b.status.text = getString(R.string.search_failed) }
            }
        }
    }

    private fun showSearch(items: List<WordItem>, banner: String?) {
        if (_b == null) return
        adapter.favoriteIds = favorites.ids()
        adapter.submitList(items) { b.results.scheduleLayoutAnimation() }
        b.status.text = when {
            items.isEmpty() -> getString(R.string.search_empty)
            banner != null -> banner + "　" + getString(R.string.search_count, items.size)
            else -> getString(R.string.search_count, items.size)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        job?.cancel()
        _b = null
    }
}
