package com.group15.yuanyu.data.model

import com.google.gson.annotations.SerializedName

/** 後端 POST /api/v1/dictionary/key/ 的請求 */
data class KeywordRequest(val keyword: String, val tribe: String)

/** POST /api/v1/dictionary/all/：列出某族語全部詞條（分頁、可依首字母篩選） */
data class AllWordsRequest(val tribe: String, val limit: Int, val offset: Int, val letter: String?)

data class AllWordsResponse(
    @SerializedName("all_results") val results: Map<String, List<WordResult>>?,
    val total: Int?,
    @SerializedName("available_letters") val letters: List<String>?,
)

/** 後端回應：exact（完全符合）與 fuzzy（相近，依分類分組） */
data class KeyResponse(
    @SerializedName("exact_match_results") val exact: Map<String, List<WordResult>>?,
    @SerializedName("fuzzy_match_results") val fuzzy: Map<String, Map<String, List<WordResult>>>?,
)

data class WordResult(
    val id: String?,
    val tribe: String?,
    val dialect: String?,
    val name: String?,
    val explanationItems: List<ExplanationItem>?,
)

data class ExplanationItem(
    val chineseExplanation: String?,
    val partOfSpeech: List<Any?>?,
)

/** App 內部使用的扁平詞條（同時用於查詢結果、快取與收藏） */
data class WordItem(
    val wordId: String,
    val tribe: String,
    val dialect: String,
    val name: String,
    val meaning: String,
    val pos: String,
)

/** 族語選項：display 給人看，api 是後端要的參數 */
data class Tribe(val display: String, val api: String) {
    override fun toString() = display

    companion object {
        val ALL = listOf(
            Tribe("泰雅語", "泰雅"),
            Tribe("阿美語", "阿美"),
            Tribe("布農語", "布農"),
            Tribe("噶瑪蘭語", "噶瑪蘭"),
            Tribe("排灣語", "排灣"),
        )
    }
}

data class StudySession(
    val id: Long,
    val tribe: String,
    val plannedMin: Int,
    val startAt: Long,
    val endAt: Long,
    val status: String,
) {
    companion object {
        const val STATUS_DONE = "done"
        const val STATUS_EARLY = "early"
    }
}

data class PageStat(val page: String, val totalSec: Long, val visits: Int)
