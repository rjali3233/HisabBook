package com.hisabbook.app.domain

enum class AppLanguage(val tag: String, val isRtl: Boolean) {
    ENGLISH("en", false),
    URDU("ur", true);

    companion object {
        fun fromTag(tag: String?): AppLanguage = entries.firstOrNull { it.tag == tag } ?: ENGLISH
    }
}
