package com.group15.yuanyu.ui.favorites

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.group15.yuanyu.R
import com.group15.yuanyu.data.db.FavoriteDao
import com.group15.yuanyu.databinding.FragmentFavoritesBinding
import com.group15.yuanyu.ui.search.WordAdapter
import com.group15.yuanyu.util.BaseFragment

class FavoritesFragment : BaseFragment() {
    override val pageName = "收藏"

    private var _b: FragmentFavoritesBinding? = null
    private val b get() = _b!!
    private lateinit var dao: FavoriteDao
    private lateinit var adapter: WordAdapter

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _b = FragmentFavoritesBinding.inflate(inflater, container, false)
        return b.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        dao = FavoriteDao(requireContext().applicationContext)
        adapter = WordAdapter(WordAdapter.Mode.FAVORITES) { w ->
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.fav_confirm_title)
                .setMessage(getString(R.string.fav_confirm_message, w.name))
                .setNegativeButton(R.string.btn_cancel, null)
                .setPositiveButton(R.string.btn_remove) { _, _ ->
                    dao.remove(w.wordId)
                    Toast.makeText(requireContext(), R.string.fav_removed, Toast.LENGTH_SHORT).show()
                    reload()
                }
                .show()
        }
        b.list.layoutManager = LinearLayoutManager(requireContext())
        b.list.adapter = adapter
    }

    override fun onResume() {
        super.onResume()
        reload()
    }

    private fun reload() {
        val items = dao.all()
        adapter.submitList(items)
        b.empty.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _b = null
    }
}
