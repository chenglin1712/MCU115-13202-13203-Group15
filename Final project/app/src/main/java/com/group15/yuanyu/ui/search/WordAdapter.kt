package com.group15.yuanyu.ui.search

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.group15.yuanyu.R
import com.group15.yuanyu.data.model.WordItem
import com.group15.yuanyu.databinding.ItemWordBinding

/** 查詢結果與收藏頁共用：SEARCH 模式按鈕是愛心，FAVORITES 模式是移除 */
class WordAdapter(
    private val mode: Mode,
    private val onAction: (WordItem) -> Unit,
) : ListAdapter<WordItem, WordAdapter.VH>(Diff) {

    enum class Mode { SEARCH, FAVORITES }

    var favoriteIds: Set<String> = emptySet()

    class VH(val b: ItemWordBinding) : RecyclerView.ViewHolder(b.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        VH(ItemWordBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val w = getItem(position)
        val ctx = holder.itemView.context
        holder.b.name.text = w.name
        holder.b.meaning.text = w.meaning.ifBlank { ctx.getString(R.string.no_meaning) }
        holder.b.pos.visibility = if (w.pos.isBlank()) View.GONE else View.VISIBLE
        holder.b.pos.text = w.pos
        holder.b.dialect.text = w.dialect.ifBlank { w.tribe }

        val isFav = mode == Mode.SEARCH && w.wordId in favoriteIds
        when (mode) {
            Mode.SEARCH -> {
                holder.b.action.setImageResource(if (isFav) R.drawable.ic_heart_filled else R.drawable.ic_heart)
                holder.b.action.contentDescription = ctx.getString(if (isFav) R.string.cd_remove_favorite else R.string.cd_add_favorite)
            }
            Mode.FAVORITES -> {
                holder.b.action.setImageResource(R.drawable.ic_trash)
                holder.b.action.contentDescription = ctx.getString(R.string.btn_remove)
            }
        }
        holder.b.action.setOnClickListener { onAction(w) }
    }

    object Diff : DiffUtil.ItemCallback<WordItem>() {
        override fun areItemsTheSame(a: WordItem, b: WordItem) = a.wordId == b.wordId
        override fun areContentsTheSame(a: WordItem, b: WordItem) = a == b
    }
}
