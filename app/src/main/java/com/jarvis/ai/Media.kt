package com.jarvis.ai

import android.content.Context
import android.media.AudioManager
import android.view.KeyEvent

private fun mediaKey(am: AudioManager, code: Int) {
    am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
    am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
}

fun mediaCommand(context: Context, t: String): String? {
    val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
    val number = Regex("""\d+""").find(t)?.value?.toIntOrNull()

    val music = t.contains("трек") || t.contains("песн") ||
        t.contains("музык") || t.contains("композиц")
    val trackWord = t.contains("трек") || t.contains("песн") || t.contains("композиц")

    return when {
        t.contains("громкост") && number != null -> {
            val pct = number.coerceIn(0, 100)
            am.setStreamVolume(AudioManager.STREAM_MUSIC, max * pct / 100, AudioManager.FLAG_SHOW_UI)
            "Громкость $pct процентов"
        }
        t.contains("громк") && (t.contains("максим") || t.contains("полн")) -> {
            am.setStreamVolume(AudioManager.STREAM_MUSIC, max, AudioManager.FLAG_SHOW_UI)
            "Громкость на максимум"
        }
        t.contains("громче") || t.contains("прибавь") -> {
            repeat(2) {
                am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
            }
            "Громче"
        }
        t.contains("тише") || t.contains("убавь") -> {
            repeat(2) {
                am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
            }
            "Тише"
        }
        t.contains("без звука") || t.contains("выключи звук") -> {
            am.setStreamVolume(AudioManager.STREAM_MUSIC, 0, AudioManager.FLAG_SHOW_UI)
            "Звук выключен"
        }
        (t.contains("следующ") || t.contains("переключи")) && trackWord -> {
            mediaKey(am, KeyEvent.KEYCODE_MEDIA_NEXT)
            "Следующий трек"
        }
        (t.contains("предыдущ") || t.contains("верни")) && trackWord -> {
            mediaKey(am, KeyEvent.KEYCODE_MEDIA_PREVIOUS)
            "Предыдущий трек"
        }
        t.contains("пауз") ||
            ((t.contains("останови") || t.contains("выключи") || t.contains("выруби")) && music) -> {
            mediaKey(am, KeyEvent.KEYCODE_MEDIA_PAUSE)
            "Пауза"
        }
        (t.contains("включи") || t.contains("продолж") || t.contains("играй")) && music -> {
            mediaKey(am, KeyEvent.KEYCODE_MEDIA_PLAY)
            "Включаю"
        }
        else -> null
    }
}
