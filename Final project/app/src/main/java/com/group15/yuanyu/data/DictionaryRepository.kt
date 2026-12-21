package com.group15.yuanyu.data

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.group15.yuanyu.data.api.ApiClient
import com.group15.yuanyu.data.db.CacheDao
import com.group15.yuanyu.data.model.AllWordsRequest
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

/** 一頁全部單字（total 是該族語／字母的總筆數，letters 是可用的首字母） */
data class WordPage(val items: List<WordItem>, val total: Int, val letters: List<String>)

sealed interface BrowseOutcome {
    data class Page(val page: WordPage, val fromCache: Boolean) : BrowseOutcome
    data object OfflineNoCache : BrowseOutcome
    data class Failed(val message: String?) : BrowseOutcome
}

class DictionaryRepository(context: Context) {
    private val cache = CacheDao(context)
    private val gson = Gson()
    private val listType = object : TypeToken<List<WordItem>>() {}.type

    /** 列出全部單字的一頁；成功就寫入快取，連不上網路就讀同一頁的快取 */
    suspend fun browse(tribe: Tribe, letter: String?, offset: Int): BrowseOutcome = withContext(Dispatchers.IO) {
        val key = "#all/${letter.orEmpty()}/$offset"
        try {
            val resp = ApiClient.dictionary.all(AllWordsRequest(tribe.api, PAGE_SIZE, offset, letter))
            val seen = HashSet<String>()
            val items = resp.results.orEmpty().entries
                .sortedBy { it.key.toIntOrNull() ?: Int.MAX_VALUE }
                .flatMap { it.value }
                .mapNotNull { toItem(it, tribe) }
                .filter { seen.add(it.wordId) }
            val page = WordPage(items, resp.total ?: items.size, resp.letters.orEmpty())
            cache.put(tribe.api, key, gson.toJson(page))
            BrowseOutcome.Page(page, fromCache = false)
        } catch (e: IOException) {
            val json = cache.get(tribe.api, key)
            if (json != null) BrowseOutcome.Page(gson.fromJson(json, WordPage::class.java), fromCache = true)
            else BrowseOutcome.OfflineNoCache
        } catch (e: Exception) {
            BrowseOutcome.Failed(e.message)
        }
    }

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

    private fun toItem(w: WordResult, tribe: Tribe): WordItem? {
        val id = w.id ?: return null
        val name = w.name?.takeIf { it.isNotBlank() } ?: return null
        val meaning = w.explanationItems.orEmpty()
            .mapNotNull { it.chineseExplanation?.takeIf { s -> s.isNotBlank() } }
            .distinct().joinToString("；")
        val pos = w.explanationItems.orEmpty()
            .flatMap { it.partOfSpeech.orEmpty() }
            .mapNotNull { it?.toString()?.takeIf { s -> s.isNotBlank() } }
            .distinct().joinToString("、")
        return WordItem(id, tribe.display, w.dialect.orEmpty(), name, meaning, pos)
    }

    /** exact 在前、fuzzy 在後，依 id 去重，最多 100 筆 */
    private fun flatten(resp: KeyResponse, tribe: Tribe): List<WordItem> {
        val seen = LinkedHashSet<String>()
        val out = ArrayList<WordItem>()
        fun add(w: WordResult) {
            if (out.size >= MAX_ITEMS) return
            val item = toItem(w, tribe) ?: return
            if (seen.add(item.wordId)) out.add(item)
        }
        resp.exact.orEmpty().values.flatten().forEach(::add)
        resp.fuzzy.orEmpty().values.forEach { byCategory -> byCategory.values.flatten().forEach(::add) }
        return out
    }

    companion object {
        const val PAGE_SIZE = 50
        private const val MAX_ITEMS = 100
    }
}
