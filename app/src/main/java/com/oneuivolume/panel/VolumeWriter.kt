package com.oneuivolume.panel

import android.media.AudioManager
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.util.SparseIntArray

/**
 * Menulis volume sistem di thread terpisah supaya geseran bar tidak tersendat
 * (panggilan ke AudioManager itu IPC dan bisa lambat). Permintaan yang menumpuk
 * digabung: hanya target terbaru per stream yang dikerjakan.
 */
class VolumeWriter(
    private val audio: AudioManager,
    private val onResult: (stream: Int, level: Int, requested: Int) -> Unit
) {
    private val thread = HandlerThread("volume-writer").apply { start() }
    private val bg = Handler(thread.looper)
    private val main = Handler(Looper.getMainLooper())
    private val lock = Any()
    private val pending = SparseIntArray()
    private var scheduled = false

    private val drain = Runnable {
        while (true) {
            var stream = 0
            var target = 0
            var has = false
            synchronized(lock) {
                if (pending.size() > 0) {
                    stream = pending.keyAt(0)
                    target = pending.valueAt(0)
                    pending.removeAt(0)
                    has = true
                } else {
                    scheduled = false
                }
            }
            if (!has) break
            val res = VolumeOps.set(audio, stream, target)
            val s = stream
            val t = target
            main.post { onResult(s, res, t) }
        }
    }

    fun request(stream: Int, target: Int) {
        var start = false
        synchronized(lock) {
            pending.put(stream, target)
            if (!scheduled) { scheduled = true; start = true }
        }
        if (start) bg.post(drain)
    }

    fun quit() { thread.quitSafely() }
}
