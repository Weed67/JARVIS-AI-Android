package com.jarvis.ai

import android.content.Context
import android.media.MediaPlayer

object Sfx {
    private var player: MediaPlayer? = null

    fun play(context: Context, prefix: String, onDone: () -> Unit): Boolean {
        val names = context.assets.list("sounds")?.filter { it.startsWith(prefix) } ?: emptyList()
        if (names.isEmpty()) return false
        return try {
            stop()
            val afd = context.assets.openFd("sounds/" + names.random())
            val mp = MediaPlayer()
            mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            afd.close()
            mp.setOnCompletionListener {
                it.release()
                if (player === it) player = null
                onDone()
            }
            mp.setOnErrorListener { m, _, _ ->
                m.release()
                if (player === m) player = null
                onDone()
                true
            }
            mp.prepare()
            mp.start()
            player = mp
            true
        } catch (e: Exception) {
            false
        }
    }

    fun stop() {
        try { player?.release() } catch (_: Exception) {}
        player = null
    }
}
