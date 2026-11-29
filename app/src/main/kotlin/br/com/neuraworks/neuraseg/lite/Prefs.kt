package br.com.neuraworks.neuraseg.lite

import android.content.Context

object Prefs {
    private const val FILE = "neuraseg_lite_prefs"
    private const val KEY_RESIZE_MODE = "resize_mode"
    private const val KEY_BRILHO = "brilho"

    private fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun getResizeMode(context: Context): Int = prefs(context).getInt(KEY_RESIZE_MODE, 0)

    fun setResizeMode(context: Context, modo: Int) {
        prefs(context).edit().putInt(KEY_RESIZE_MODE, modo).apply()
    }

    fun getBrilho(context: Context): Float = prefs(context).getFloat(KEY_BRILHO, -1f)

    fun setBrilho(context: Context, valor: Float) {
        prefs(context).edit().putFloat(KEY_BRILHO, valor).apply()
    }
}
