package com.oneuivolume.panel

import android.content.Context
import android.media.AudioManager
import kotlin.math.roundToInt

fun Context.dp(v: Number): Int = (v.toFloat() * resources.displayMetrics.density).roundToInt()
fun Context.dpf(v: Number): Float = v.toFloat() * resources.displayMetrics.density

data class StreamDef(val stream: Int, val label: String, val icon: Int)

object Streams {
    val all = listOf(
        StreamDef(AudioManager.STREAM_MUSIC, "Media", R.drawable.ic_music),
        StreamDef(AudioManager.STREAM_VOICE_CALL, "Panggilan", R.drawable.ic_call),
        StreamDef(AudioManager.STREAM_RING, "Dering", R.drawable.ic_ring),
        StreamDef(AudioManager.STREAM_NOTIFICATION, "Notifikasi", R.drawable.ic_notif),
        StreamDef(AudioManager.STREAM_ALARM, "Alarm", R.drawable.ic_alarm),
        StreamDef(AudioManager.STREAM_SYSTEM, "Sistem", R.drawable.ic_system)
    )

    /** Stream utama di posisi pertama (bar yang tampil saat panel masih ringkas). */
    fun ordered(primary: Int): List<StreamDef> {
        val first = all.first { it.stream == primary }
        return listOf(first) + all.filter { it.stream != primary }
    }
}
