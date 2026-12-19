package com.group15.yuanyu.data.provider

import android.content.ContentProvider
import android.content.ContentValues
import android.content.UriMatcher
import android.database.Cursor
import android.net.Uri
import com.group15.yuanyu.data.db.YuanyuDbHelper

/** Content Provider：提供學習紀錄（study_sessions），紀錄頁用 ContentResolver 查詢 */
class StudyRecordProvider : ContentProvider() {

    companion object {
        const val AUTHORITY = "com.group15.yuanyu.provider"
        val CONTENT_URI: Uri = Uri.parse("content://$AUTHORITY/sessions")
        private const val SESSIONS = 1
        private const val SESSION_ID = 2
        private val matcher = UriMatcher(UriMatcher.NO_MATCH).apply {
            addURI(AUTHORITY, "sessions", SESSIONS)
            addURI(AUTHORITY, "sessions/#", SESSION_ID)
        }
    }

    override fun onCreate(): Boolean = true

    override fun query(
        uri: Uri, projection: Array<String>?, selection: String?,
        selectionArgs: Array<String>?, sortOrder: String?,
    ): Cursor {
        val ctx = requireNotNull(context)
        val db = YuanyuDbHelper.get(ctx).readableDatabase
        val cursor = when (matcher.match(uri)) {
            SESSIONS -> db.query("study_sessions", projection, selection, selectionArgs, null, null, sortOrder ?: "start_at DESC")
            SESSION_ID -> db.query("study_sessions", projection, "id = ?", arrayOf(uri.lastPathSegment), null, null, null)
            else -> throw IllegalArgumentException("Unknown URI: $uri")
        }
        cursor.setNotificationUri(ctx.contentResolver, CONTENT_URI)
        return cursor
    }

    override fun getType(uri: Uri): String? = when (matcher.match(uri)) {
        SESSIONS -> "vnd.android.cursor.dir/vnd.$AUTHORITY.sessions"
        SESSION_ID -> "vnd.android.cursor.item/vnd.$AUTHORITY.sessions"
        else -> null
    }

    // 紀錄只由計時服務直接寫入資料庫，Provider 對外唯讀
    override fun insert(uri: Uri, values: ContentValues?): Uri? = throw UnsupportedOperationException("read-only")
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<String>?): Int = throw UnsupportedOperationException("read-only")
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<String>?): Int = throw UnsupportedOperationException("read-only")
}
