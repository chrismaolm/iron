package com.example.i18n

enum class AppLanguage(val code: String, val nativeName: String) {
    ZH("zh", "简体中文"),
    EN("en", "English"),
    JA("ja", "日本語"),
    KO("ko", "한국어"),
    ES("es", "Español");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code } ?: ZH
    }
}
