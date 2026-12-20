package com.example

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class TileCacheDatabaseHelper private constructor(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DATABASE_NAME, null, DATABASE_VERSION) {

    init {
        setWriteAheadLoggingEnabled(true)
    }

    // Fast 24 MB in-memory LRU cache for map tiles to eliminate disk reads on pan/zoom
    private val memoryCache = object : android.util.LruCache<String, TileData>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: TileData): Int {
            return (value.data.size + key.length * 2 + 64).coerceAtLeast(1)
        }
    }

    companion object {
        private const val DATABASE_NAME = "geogis_tile_cache.db"
        private const val DATABASE_VERSION = 1
        private const val TABLE_TILE_CACHE = "tile_cache"
        
        private const val COLUMN_URL_KEY = "url_key"
        private const val COLUMN_DATA = "tile_data"
        private const val COLUMN_CONTENT_TYPE = "content_type"
        private const val COLUMN_CREATED_AT = "created_at"

        @Volatile
        private var instance: TileCacheDatabaseHelper? = null

        fun getInstance(context: Context): TileCacheDatabaseHelper {
            return instance ?: synchronized(this) {
                instance ?: TileCacheDatabaseHelper(context).also { instance = it }
            }
        }
    }

    override fun onCreate(db: SQLiteDatabase) {
        val createTable = """
            CREATE TABLE IF NOT EXISTS $TABLE_TILE_CACHE (
                $COLUMN_URL_KEY TEXT PRIMARY KEY,
                $COLUMN_DATA BLOB,
                $COLUMN_CONTENT_TYPE TEXT,
                $COLUMN_CREATED_AT INTEGER
            )
        """.trimIndent()
        db.execSQL(createTable)
    }

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        try {
            db.execSQL("PRAGMA synchronous = NORMAL")
            db.execSQL("PRAGMA temp_store = MEMORY")
        } catch (_: Exception) {}
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE_TILE_CACHE")
        onCreate(db)
    }

    fun getTile(url: String): TileData? {
        val cachedTile = memoryCache.get(url)
        if (cachedTile != null) return cachedTile

        return try {
            val db = readableDatabase
            db.query(
                TABLE_TILE_CACHE,
                arrayOf(COLUMN_DATA, COLUMN_CONTENT_TYPE),
                "$COLUMN_URL_KEY = ?",
                arrayOf(url),
                null, null, null
            ).use {
                if (it.moveToFirst()) {
                    val data = it.getBlob(0)
                    val contentType = it.getString(1)
                    if (data != null && contentType != null) {
                        val tile = TileData(data, contentType)
                        memoryCache.put(url, tile)
                        tile
                    } else null
                } else null
            }
        } catch (_: Exception) {
            null
        }
    }

    fun putTile(url: String, data: ByteArray, contentType: String) {
        val tile = TileData(data, contentType)
        memoryCache.put(url, tile)
        try {
            val db = writableDatabase
            val values = ContentValues().apply {
                put(COLUMN_URL_KEY, url)
                put(COLUMN_DATA, data)
                put(COLUMN_CONTENT_TYPE, contentType)
                put(COLUMN_CREATED_AT, System.currentTimeMillis())
            }
            db.insertWithOnConflict(
                TABLE_TILE_CACHE,
                null,
                values,
                SQLiteDatabase.CONFLICT_REPLACE
            )
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun getCacheStats(): Pair<Int, Long> {
        return try {
            val db = readableDatabase
            db.rawQuery("SELECT COUNT(*), COALESCE(SUM(LENGTH($COLUMN_DATA)), 0) FROM $TABLE_TILE_CACHE", null).use { c ->
                if (c.moveToFirst()) Pair(c.getInt(0), c.getLong(1)) else Pair(0, 0L)
            }
        } catch (_: Exception) {
            Pair(0, 0L)
        }
    }

    fun clearCache() {
        memoryCache.evictAll()
        try {
            writableDatabase.delete(TABLE_TILE_CACHE, null, null)
        } catch (_: Exception) {}
    }
}

data class TileData(val data: ByteArray, val contentType: String)
