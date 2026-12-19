package com.group15.yuanyu.data.db

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/** 本機 SQLite：收藏、查詢快取、學習紀錄、頁面停留、回饋，共五張表 */
class YuanyuDbHelper private constructor(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE favorites(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                word_id TEXT NOT NULL UNIQUE,
                tribe TEXT NOT NULL, dialect TEXT, name TEXT NOT NULL,
                meaning TEXT, pos TEXT, created_at INTEGER NOT NULL)""",
        )
        db.execSQL(
            """CREATE TABLE search_cache(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                tribe TEXT NOT NULL, keyword TEXT NOT NULL,
                json TEXT NOT NULL, updated_at INTEGER NOT NULL,
                UNIQUE(tribe, keyword))""",
        )
        db.execSQL(
            """CREATE TABLE study_sessions(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                uid TEXT, tribe TEXT NOT NULL, planned_min INTEGER NOT NULL,
                start_at INTEGER NOT NULL, end_at INTEGER NOT NULL, status TEXT NOT NULL)""",
        )
        db.execSQL(
            """CREATE TABLE page_visits(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                page TEXT NOT NULL, enter_at INTEGER NOT NULL,
                leave_at INTEGER NOT NULL, duration_sec INTEGER NOT NULL)""",
        )
        db.execSQL(
            """CREATE TABLE feedback(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                uid TEXT, type TEXT NOT NULL, rating INTEGER NOT NULL,
                content TEXT NOT NULL, created_at INTEGER NOT NULL)""",
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // 第一版沒有升級路徑
    }

    companion object {
        const val DB_NAME = "yuanyu.db"
        private const val DB_VERSION = 1

        @Volatile
        private var instance: YuanyuDbHelper? = null

        fun get(context: Context): YuanyuDbHelper =
            instance ?: synchronized(this) {
                instance ?: YuanyuDbHelper(context).also { instance = it }
            }
    }
}
