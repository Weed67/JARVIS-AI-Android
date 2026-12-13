package com.jarvis.ai

import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private fun plural(n: Int, one: String, few: String, many: String): String {
    val a = Math.abs(n) % 100
    val b = a % 10
    return when {
        a in 11..14 -> many
        b == 1 -> one
        b in 2..4 -> few
        else -> many
    }
}

fun timeDateReply(t: String): String? {
    return when {
        t.contains("который час") || t.contains("сколько времени") || t.contains("сколько время") -> {
            val c = Calendar.getInstance()
            val h = c.get(Calendar.HOUR_OF_DAY)
            val m = c.get(Calendar.MINUTE)
            val tail = if (m == 0) "ровно" else "$m ${plural(m, "минута", "минуты", "минут")}"
            "Сейчас $h ${plural(h, "час", "часа", "часов")} $tail"
        }
        t.contains("какое число") || t.contains("какая дата") ||
            t.contains("какой сегодня день") || t.contains("день недели") -> {
            "Сегодня " + SimpleDateFormat("d MMMM, EEEE", Locale("ru")).format(Date())
        }
        else -> null
    }
}

fun isWeatherQuery(t: String): Boolean =
    t.contains("погод") || t.contains("сколько градус") || t.contains("какая температура")

private fun weatherText(code: Int): String = when (code) {
    0 -> "ясно"
    1, 2 -> "малооблачно"
    3 -> "пасмурно"
    45, 48 -> "туман"
    in 51..57 -> "морось"
    in 61..67 -> "дождь"
    in 71..77 -> "снег"
    in 80..82 -> "ливень"
    85, 86 -> "снегопад"
    in 95..99 -> "гроза"
    else -> "переменная облачность"
}

private fun tempText(v: Double): String {
    val n = Math.round(v).toInt()
    val word = plural(n, "градус", "градуса", "градусов")
    return if (n < 0) "минус ${-n} $word" else "$n $word"
}

fun weatherAsync(onAnswer: (String) -> Unit) {
    Thread {
        val msg = try {
            val url = URL("https://api.open-meteo.com/v1/forecast?latitude=54.78&longitude=32.04&current=temperature_2m,apparent_temperature,weather_code,wind_speed_10m&wind_speed_unit=ms&timezone=auto")
            val conn = url.openConnection() as HttpURLConnection
            conn.connectTimeout = 8000
            conn.readTimeout = 8000
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            val cur = JSONObject(body).getJSONObject("current")
            val temp = cur.getDouble("temperature_2m")
            val feels = cur.getDouble("apparent_temperature")
            val code = cur.getInt("weather_code")
            val wind = Math.round(cur.getDouble("wind_speed_10m")).toInt()
            "В Смоленске ${weatherText(code)}, ${tempText(temp)}, ощущается как ${tempText(feels)}, ветер $wind ${plural(wind, "метр", "метра", "метров")} в секунду"
        } catch (e: Exception) {
            "Не удалось узнать погоду"
        }
        Handler(Looper.getMainLooper()).post { onAnswer(msg) }
    }.start()
}
