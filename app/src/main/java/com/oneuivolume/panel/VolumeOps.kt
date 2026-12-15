package com.oneuivolume.panel

import android.media.AudioManager

/** Satu pintu untuk mengubah volume sistem, dengan cadangan kalau cara pertama diabaikan sistem. */
object VolumeOps {

    /** Set volume ke [target]. Mengembalikan level sebenarnya setelah dicoba. */
    fun set(audio: AudioManager, stream: Int, target: Int): Int {
        val max = audio.getStreamMaxVolume(stream)
        val t = target.coerceIn(0, max)
        val before = audio.getStreamVolume(stream)
        if (before == t) return before

        try { audio.setStreamVolume(stream, t, 0) } catch (e: SecurityException) { }
        var cur = audio.getStreamVolume(stream)

        if (cur == before) {
            // setStreamVolume tidak berpengaruh sama sekali -> coba naik/turun bertahap
            var guard = max + 2
            while (cur != t && guard-- > 0) {
                val dir = if (cur < t) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER
                try { audio.adjustStreamVolume(stream, dir, 0) } catch (e: SecurityException) { break }
                val n = audio.getStreamVolume(stream)
                if (n == cur) break
                cur = n
            }
        }
        return cur
    }

    /** Naik/turun satu langkah (untuk tombol volume fisik). */
    fun step(audio: AudioManager, stream: Int, dir: Int): Int {
        val before = audio.getStreamVolume(stream)
        try { audio.adjustStreamVolume(stream, dir, 0) } catch (e: SecurityException) { }
        var cur = audio.getStreamVolume(stream)
        if (cur == before) {
            val target = if (dir == AudioManager.ADJUST_RAISE) before + 1 else before - 1
            if (target in 0..audio.getStreamMaxVolume(stream)) cur = set(audio, stream, target)
        }
        return cur
    }
}
