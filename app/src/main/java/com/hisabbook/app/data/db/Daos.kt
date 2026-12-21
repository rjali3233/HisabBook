package com.hisabbook.app.data.db

import android.content.ContentValues
import android.database.Cursor
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.mapLatest

@Singleton
class ShopDao @Inject constructor(private val db: HisabDatabase) {

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeShop(): Flow<ShopEntity?> =
        db.changes.mapLatest { getShop() }.distinctUntilChanged()

    suspend fun getShop(): ShopEntity? = db.read { sql ->
        sql.query("shop", null, null, null, null, null, "id ASC", "1").use { c ->
            if (c.moveToFirst()) c.toShop() else null
        }
    }

    suspend fun insert(shop: ShopEntity): Long = db.transaction { sql ->
        sql.insertOrThrow("shop", null, shop.toValues())
    }

    suspend fun update(shop: ShopEntity) {
        db.transaction { sql ->
            sql.update("shop", shop.toValues(), "id = ?", arrayOf(shop.id.toString()))
        }
    }

    private fun ShopEntity.toValues() = ContentValues().apply {
        put("name", name)
        put("phone", phone)
        put("currency_code", currencyCode)
        put("created_at", createdAt)
        put("updated_at", updatedAt)
    }

    private fun Cursor.toShop() = ShopEntity(
        id = getLong(getColumnIndexOrThrow("id")),
        name = getString(getColumnIndexOrThrow("name")),
        phone = getString(getColumnIndexOrThrow("phone")),
        currencyCode = getString(getColumnIndexOrThrow("currency_code")),
        createdAt = getLong(getColumnIndexOrThrow("created_at")),
        updatedAt = getLong(getColumnIndexOrThrow("updated_at"))
    )
}

@Singleton
class AppSettingsDao @Inject constructor(private val db: HisabDatabase) {

    suspend fun get(key: String): String? = db.read { sql ->
        sql.query("app_settings", arrayOf("value"), "key = ?", arrayOf(key), null, null, null).use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }

    suspend fun put(setting: AppSettingsEntity) {
        db.transaction { sql ->
            val values = ContentValues().apply {
                put("key", setting.key)
                put("value", setting.value)
            }
            sql.insertWithOnConflict("app_settings", null, values, android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE)
        }
    }
}
