package com.group15.yuanyu.data.db

import android.content.ContentValues
import android.content.Context
import com.group15.yuanyu.data.model.PageStat
import com.group15.yuanyu.data.model.StudySession
import com.group15.yuanyu.data.model.WordItem

class FavoriteDao(context: Context) {
    private val helper = YuanyuDbHelper.get(context)

    fun add(w: WordItem) {
        val v = ContentValues().apply {
            put("word_id", w.wordId); put("tribe", w.tribe); put("dialect", w.dialect)
            put("name", w.name); put("meaning", w.meaning); put("pos", w.pos)
            put("created_at", System.currentTimeMillis())
        }
        helper.writableDatabase.insertWithOnConflict("favorites", null, v, android.database.sqlite.SQLiteDatabase.CONFLICT_IGNORE)
    }

    fun remove(wordId: String) {
        helper.writableDatabase.delete("favorites", "word_id = ?", arrayOf(wordId))
    }

    fun ids(): Set<String> {
        val out = HashSet<String>()
        helper.readableDatabase.rawQuery("SELECT word_id FROM favorites", null).use { c ->
            while (c.moveToNext()) out.add(c.getString(0))
        }
        return out
    }

    fun all(): List<WordItem> {
        val out = ArrayList<WordItem>()
        helper.readableDatabase.rawQuery(
            "SELECT word_id, tribe, dialect, name, meaning, pos FROM favorites ORDER BY created_at DESC", null,
        ).use { c ->
            while (c.moveToNext()) {
                out.add(WordItem(c.getString(0), c.getString(1), c.getString(2) ?: "", c.getString(3), c.getString(4) ?: "", c.getString(5) ?: ""))
            }
        }
        return out
    }
}

class CacheDao(context: Context) {
    private val helper = YuanyuDbHelper.get(context)

    fun put(tribe: String, keyword: String, json: String) {
        val v = ContentValues().apply {
            put("tribe", tribe); put("keyword", keyword); put("json", json)
            put("updated_at", System.currentTimeMillis())
        }
        helper.writableDatabase.insertWithOnConflict("search_cache", null, v, android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun get(tribe: String, keyword: String): String? =
        helper.readableDatabase.rawQuery(
            "SELECT json FROM search_cache WHERE tribe = ? AND keyword = ?", arrayOf(tribe, keyword),
        ).use { c -> if (c.moveToFirst()) c.getString(0) else null }
}

class SessionDao(context: Context) {
    private val helper = YuanyuDbHelper.get(context)

    fun insert(uid: String?, tribe: String, plannedMin: Int, startAt: Long, endAt: Long, status: String) {
        val v = ContentValues().apply {
            put("uid", uid); put("tribe", tribe); put("planned_min", plannedMin)
            put("start_at", startAt); put("end_at", endAt); put("status", status)
        }
        helper.writableDatabase.insert("study_sessions", null, v)
    }

    companion object {
        fun fromCursor(c: android.database.Cursor) = StudySession(
            id = c.getLong(c.getColumnIndexOrThrow("id")),
            tribe = c.getString(c.getColumnIndexOrThrow("tribe")),
            plannedMin = c.getInt(c.getColumnIndexOrThrow("planned_min")),
            startAt = c.getLong(c.getColumnIndexOrThrow("start_at")),
            endAt = c.getLong(c.getColumnIndexOrThrow("end_at")),
            status = c.getString(c.getColumnIndexOrThrow("status")),
        )
    }
}

class PageVisitDao(context: Context) {
    private val helper = YuanyuDbHelper.get(context)

    fun insert(page: String, enterAt: Long, leaveAt: Long) {
        val v = ContentValues().apply {
            put("page", page); put("enter_at", enterAt); put("leave_at", leaveAt)
            put("duration_sec", ((leaveAt - enterAt) / 1000).toInt())
        }
        helper.writableDatabase.insert("page_visits", null, v)
    }

    fun stats(): List<PageStat> {
        val out = ArrayList<PageStat>()
        helper.readableDatabase.rawQuery(
            "SELECT page, SUM(duration_sec), COUNT(*) FROM page_visits GROUP BY page ORDER BY SUM(duration_sec) DESC", null,
        ).use { c ->
            while (c.moveToNext()) out.add(PageStat(c.getString(0), c.getLong(1), c.getInt(2)))
        }
        return out
    }
}

class FeedbackDao(context: Context) {
    private val helper = YuanyuDbHelper.get(context)

    fun insert(uid: String?, type: String, rating: Int, content: String) {
        val v = ContentValues().apply {
            put("uid", uid); put("type", type); put("rating", rating)
            put("content", content); put("created_at", System.currentTimeMillis())
        }
        helper.writableDatabase.insert("feedback", null, v)
    }
}
