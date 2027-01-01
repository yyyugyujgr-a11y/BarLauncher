package com.barlauncher

import android.content.Context

object Prefs {
    private const val NAME = "barlauncher_prefs"

    private fun sp(c: Context) = c.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    fun iconSize(c: Context) = sp(c).getInt("iconSize", 46)
    fun columns(c: Context) = sp(c).getInt("columns", 4)
    fun topMargin(c: Context) = sp(c).getInt("topMargin", 110)
    fun musicSeconds(c: Context) = sp(c).getInt("musicSeconds", 6)
    fun appsCount(c: Context) = sp(c).getInt("appsCount", 5)
    fun handleVisible(c: Context) = sp(c).getBoolean("handleVisible", true)
    fun swipeDistance(c: Context) = sp(c).getInt("swipeDistance", 30)

    fun setInt(c: Context, key: String, value: Int) {
        sp(c).edit().putInt(key, value).apply()
    }

    fun setBool(c: Context, key: String, value: Boolean) {
        sp(c).edit().putBoolean(key, value).apply()
    }
}
