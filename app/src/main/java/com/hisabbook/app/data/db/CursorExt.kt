package com.hisabbook.app.data.db

import android.database.Cursor

internal fun Cursor.cStr(name: String): String = getString(getColumnIndexOrThrow(name))

internal fun Cursor.cStrOrNull(name: String): String? =
    getColumnIndexOrThrow(name).let { if (isNull(it)) null else getString(it) }

internal fun Cursor.cLong(name: String): Long = getLong(getColumnIndexOrThrow(name))

internal fun Cursor.cLongOrNull(name: String): Long? =
    getColumnIndexOrThrow(name).let { if (isNull(it)) null else getLong(it) }

internal fun Cursor.cInt(name: String): Int = getInt(getColumnIndexOrThrow(name))
