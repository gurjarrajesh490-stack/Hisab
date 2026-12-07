package com.example.util

import android.content.Context

object LanguagePrefs {
    private const val PREFS_NAME = "truck_hisab_language_prefs"
    private const val KEY_LANGUAGE_CODE = "selected_language_code"
    private const val KEY_HAS_CHOSEN_ON_LOGIN = "has_chosen_language_on_login"

    fun getSavedLanguage(context: Context): AppLanguage {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val code = prefs.getString(KEY_LANGUAGE_CODE, AppLanguage.HI.code)
        return AppLanguage.fromCode(code)
    }

    fun hasChosenLanguage(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_HAS_CHOSEN_ON_LOGIN, false)
    }

    fun saveLanguage(context: Context, language: AppLanguage, markChosen: Boolean = true) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LANGUAGE_CODE, language.code)
            .apply {
                if (markChosen) putBoolean(KEY_HAS_CHOSEN_ON_LOGIN, true)
            }
            .apply()
    }
}
