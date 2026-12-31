package org.jellyfin.androidtv.betterfin.search

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class SearchIndexMeta(
	val serverId: String,
	val userId: String,
	val lastSyncEpochMs: Long,
	val lastRemovalCheckEpochMs: Long,
)

class SearchIndexStore(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {
	override fun onCreate(db: SQLiteDatabase) {
		db.execSQL(
			"""
			CREATE TABLE meta (
				server_id TEXT NOT NULL,
				user_id TEXT NOT NULL,
				last_sync_ms INTEGER NOT NULL,
				last_removal_check_ms INTEGER NOT NULL,
				PRIMARY KEY (server_id, user_id)
			)
			""".trimIndent(),
		)
		db.execSQL(
			"""
			CREATE TABLE entries (
				server_id TEXT NOT NULL,
				user_id TEXT NOT NULL,
				id TEXT NOT NULL,
				name TEXT NOT NULL,
				original_title TEXT,
				sort_name TEXT,
				year INTEGER,
				type TEXT NOT NULL,
				primary_image_tag TEXT,
				PRIMARY KEY (server_id, user_id, id)
			)
			""".trimIndent(),
		)
	}

	override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
		db.execSQL("DROP TABLE IF EXISTS entries")
		db.execSQL("DROP TABLE IF EXISTS meta")
		onCreate(db)
	}

	fun readMeta(serverId: String, userId: String): SearchIndexMeta? {
		readableDatabase.query(
			"meta",
			arrayOf("last_sync_ms", "last_removal_check_ms"),
			"server_id = ? AND user_id = ?",
			arrayOf(serverId.lowercase(), userId.lowercase()),
			null,
			null,
			null,
		).use { cursor ->
			if (!cursor.moveToFirst()) return null
			return SearchIndexMeta(
				serverId = serverId,
				userId = userId,
				lastSyncEpochMs = cursor.getLong(0),
				lastRemovalCheckEpochMs = cursor.getLong(1),
			)
		}
	}

	fun readEntries(serverId: String, userId: String): List<SearchIndexEntry> {
		val entries = mutableListOf<SearchIndexEntry>()
		readableDatabase.query(
			"entries",
			arrayOf("id", "name", "original_title", "sort_name", "year", "type", "primary_image_tag"),
			"server_id = ? AND user_id = ?",
			arrayOf(serverId.lowercase(), userId.lowercase()),
			null,
			null,
			null,
		).use { cursor ->
			while (cursor.moveToNext()) {
				entries += SearchIndexEntry(
					id = cursor.getString(0),
					name = cursor.getString(1),
					originalTitle = cursor.getString(2),
					sortName = cursor.getString(3),
					year = if (cursor.isNull(4)) null else cursor.getInt(4),
					type = cursor.getString(5),
					primaryImageTag = cursor.getString(6),
				)
			}
		}
		return entries
	}

	fun replaceAll(serverId: String, userId: String, entries: List<SearchIndexEntry>, meta: SearchIndexMeta) {
		writableDatabase.beginTransaction()
		try {
			deleteUserRows(writableDatabase, serverId, userId)
			insertEntries(writableDatabase, serverId, userId, entries)
			writeMeta(writableDatabase, meta)
			writableDatabase.setTransactionSuccessful()
		} finally {
			writableDatabase.endTransaction()
		}
	}

	fun upsertBatch(serverId: String, userId: String, entries: List<SearchIndexEntry>) {
		if (entries.isEmpty()) return
		writableDatabase.beginTransaction()
		try {
			insertEntries(writableDatabase, serverId, userId, entries)
			writableDatabase.setTransactionSuccessful()
		} finally {
			writableDatabase.endTransaction()
		}
	}

	fun deleteIds(serverId: String, userId: String, ids: Collection<String>) {
		if (ids.isEmpty()) return
		writableDatabase.beginTransaction()
		try {
			for (id in ids) {
				writableDatabase.delete(
					"entries",
					"server_id = ? AND user_id = ? AND id = ?",
					arrayOf(serverId.lowercase(), userId.lowercase(), id.lowercase()),
				)
			}
			writableDatabase.setTransactionSuccessful()
		} finally {
			writableDatabase.endTransaction()
		}
	}

	fun writeMeta(meta: SearchIndexMeta) {
		writeMeta(writableDatabase, meta)
	}

	fun clear(serverId: String, userId: String) {
		writableDatabase.beginTransaction()
		try {
			deleteUserRows(writableDatabase, serverId, userId)
			writableDatabase.setTransactionSuccessful()
		} finally {
			writableDatabase.endTransaction()
		}
	}

	fun clearAll() {
		writableDatabase.beginTransaction()
		try {
			writableDatabase.delete("entries", null, null)
			writableDatabase.delete("meta", null, null)
			writableDatabase.setTransactionSuccessful()
		} finally {
			writableDatabase.endTransaction()
		}
	}

	private fun deleteUserRows(db: SQLiteDatabase, serverId: String, userId: String) {
		val args = arrayOf(serverId.lowercase(), userId.lowercase())
		db.delete("entries", "server_id = ? AND user_id = ?", args)
		db.delete("meta", "server_id = ? AND user_id = ?", args)
	}

	private fun insertEntries(
		db: SQLiteDatabase,
		serverId: String,
		userId: String,
		entries: List<SearchIndexEntry>,
	) {
		for (entry in entries) {
			val values = ContentValues().apply {
				put("server_id", serverId.lowercase())
				put("user_id", userId.lowercase())
				put("id", entry.id.lowercase())
				put("name", entry.name)
				put("original_title", entry.originalTitle)
				put("sort_name", entry.sortName)
				if (entry.year == null) putNull("year") else put("year", entry.year)
				put("type", entry.type)
				put("primary_image_tag", entry.primaryImageTag)
			}
			db.insertWithOnConflict("entries", null, values, SQLiteDatabase.CONFLICT_REPLACE)
		}
	}

	private fun writeMeta(db: SQLiteDatabase, meta: SearchIndexMeta) {
		val values = ContentValues().apply {
			put("server_id", meta.serverId.lowercase())
			put("user_id", meta.userId.lowercase())
			put("last_sync_ms", meta.lastSyncEpochMs)
			put("last_removal_check_ms", meta.lastRemovalCheckEpochMs)
		}
		db.insertWithOnConflict("meta", null, values, SQLiteDatabase.CONFLICT_REPLACE)
	}

	companion object {
		const val DATABASE_NAME = "betterfin_search_index.db"
		const val DATABASE_VERSION = 1
	}
}
