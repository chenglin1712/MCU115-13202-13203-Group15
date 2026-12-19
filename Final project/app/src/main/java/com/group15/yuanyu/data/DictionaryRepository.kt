package com.group15.yuanyu.data

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.group15.yuanyu.data.api.ApiClient
import com.group15.yuanyu.data.db.CacheDao
import com.group15.yuanyu.data.model.KeyResponse
import com.group15.yuanyu.data.model.KeywordRequest
import com.group15.yuanyu.data.model.Tribe
import com.group15.yuanyu.data.model.WordItem
import com.group15.yuanyu.data.model.WordResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

sealed interface SearchOutcome {
    data class Online(val items: List<WordItem>) : SearchOutcome
    data class Cached(val items: List<WordItem>) : SearchOutcome
    data object OfflineNoCache : SearchOutcome
    data class Failed(val message: String?) : SearchOutcome
}

class DictionaryRepository(context: Context) {
    private val cache = CacheDao(context)
    private val gson = Gson()
    private val listType = object : TypeToken<List<WordItem>>() {}.type

    /** 先打 API；成功就寫入快取，連不上網路就讀快取 */
    suspend fun search(tribe: Tribe, keyword: String): SearchOutcome = withContext(Dispatchers.IO) {
        try {
            val resp = ApiClient.dictionary.search(KeywordRequest(keyword, tribe.api))
            val items = flatten(resp, tribe)
            cache.put(tribe.api, keyword, gson.toJson(items))
            SearchOutcome.Online(items)
        } catch (e: IOException) {
            val json = cache.get(tribe.api, keyword)
            if (json != null) {
                SearchOutcome.Cached(gson.fromJson<List<WordItem>>(json, listType))
            } else {
                SearchOutcome.OfflineNoCache
            }
        } catch (e: Exception) {
            SearchOutcome.Failed(e.message)
        }
    }

    /** exact 在前、fuzzy 在後，依 id 去重，最多 100 筆 */
    private fun flatten(resp: KeyResponse, tribe: Tribe): List<WordItem> {
        val seen = LinkedHashSet<String>()
        val out = ArrayList<WordItem>()
        fun add(w: WordResult) {
            val id = w.id ?: return
            val name = w.name?.takeIf { it.isNotBlank() } ?: return
            if (!seen.add(id) || out.size >= MAX_ITEMS) return
            val meaning = w.explanationItems.orEmpty()
                .mapNotNull { it.chineseExplanation?.takeIf { s -> s.isNotBlank() } }
                .distinct().joinToString("；")
            val pos = w.explanationItems.orEmpty()
                .flatMap { it.partOfSpeech.orEmpty() }
                .mapNotNull { it?.toString()?.takeIf { s -> s.isNotBlank() } }
                .distinct().joinToString("、")
            out.add(WordItem(id, tribe.display, w.dialect.orEmpty(), name, meaning, pos))
        }
        resp.exact.orEmpty().values.flatten().forEach(::add)
        resp.fuzzy.orEmpty().values.forEach { byCategory -> byCategory.values.flatten().forEach(::add) }
        return out
    }

    companion object {
        private const val MAX_ITEMS = 100
    }
}
