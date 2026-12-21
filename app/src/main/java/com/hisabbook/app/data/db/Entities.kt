package com.hisabbook.app.data.db

/** Single shop profile (one base currency per shop). Money elsewhere is stored as Long minor units. */
data class ShopEntity(
    val id: Long = 0,
    val name: String,
    val phone: String?,
    val currencyCode: String = "PKR",
    val createdAt: Long,
    val updatedAt: Long
)

/** Generic key/value store for settings that must travel with a backup. */
data class AppSettingsEntity(
    val key: String,
    val value: String
)
