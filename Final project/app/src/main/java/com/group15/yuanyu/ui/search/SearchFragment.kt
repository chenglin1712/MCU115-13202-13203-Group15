package com.group15.yuanyu.ui.search

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.chip.Chip
import com.group15.yuanyu.R
import com.group15.yuanyu.data.DictionaryRepository
import com.group15.yuanyu.data.SearchOutcome
import com.group15.yuanyu.data.db.FavoriteDao
import com.group15.yuanyu.data.model.Tribe
import com.group15.yuanyu.data.model.WordItem
import com.group15.yuanyu.databinding.FragmentSearchBinding
import com.group15.yuanyu.util.BaseFragment
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class SearchFragment : BaseFragment() {
    override val pageName = "查詞"

    private var _b: FragmentSearchBinding? = null
    private val b get() = _b!!
    private lateinit var repo: DictionaryRepository
    private lateinit var favorites: FavoriteDao
    private lateinit var adapter: WordAdapter
    private var job: Job? = null
    private var selectedTribe = Tribe.ALL.first()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _b = FragmentSearchBinding.inflate(inflater, container, false)
        return b.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val ctx = requireContext().applicationContext
        repo = DictionaryRepository(ctx)
        favorites = FavoriteDao(ctx)

        Tribe.ALL.forEachIndexed { i, t ->
            val chip = Chip(requireContext()).apply {
                id = View.generateViewId()
                text = t.display
                isCheckable = true
                isChecked = i == 0
                setChipBackgroundColorResource(R.color.surface)
                setTextColor(android.content.res.ColorStateList.valueOf(resources.getColor(R.color.ink, null)))
                setOnCheckedChangeListener { _, checked -> if (checked) selectedTribe = t; refreshChipStyle() }
            }
            b.tribeChips.addView(chip)
        }
        refreshChipStyle()

        adapter = WordAdapter(WordAdapter.Mode.SEARCH) { w -> toggleFavorite(w) }
        b.results.layoutManager = LinearLayoutManager(requireContext())
        b.results.adapter = adapter

        b.btnSearch.setOnClickListener { doSearch() }
        b.keyword.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) { doSearch(); true } else false
        }
    }

    /** 被選取的族語晶片用深銅底白字 */
    private fun refreshChipStyle() {
        for (i in 0 until b.tribeChips.childCount) {
            val chip = b.tribeChips.getChildAt(i) as Chip
            val on = chip.isChecked
            chip.setChipBackgroundColorResource(if (on) R.color.copper_deep else R.color.surface)
            chip.setTextColor(resources.getColor(if (on) R.color.white else R.color.ink, null))
            chip.chipStrokeWidth = 3f
            chip.setChipStrokeColorResource(if (on) R.color.copper_deep else R.color.rule)
            chip.isCheckedIconVisible = false
        }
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

    private fun doSearch() {
        val keyword = b.keyword.text?.toString()?.trim().orEmpty()
        if (keyword.isEmpty()) return
        (requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
            .hideSoftInputFromWindow(b.keyword.windowToken, 0)

        job?.cancel()
        b.status.text = getString(R.string.search_loading)
        job = viewLifecycleOwner.lifecycleScope.launch {
            when (val r = repo.search(selectedTribe, keyword)) {
                is SearchOutcome.Online -> show(r.items, null)
                is SearchOutcome.Cached -> show(r.items, getString(R.string.search_offline_cached))
                SearchOutcome.OfflineNoCache -> { show(emptyList(), null); b.status.text = getString(R.string.search_offline_none) }
                is SearchOutcome.Failed -> { show(emptyList(), null); b.status.text = getString(R.string.search_failed) }
            }
        }
    }

    private fun show(items: List<WordItem>, banner: String?) {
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
        _b = null
    }
}
