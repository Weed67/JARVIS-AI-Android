package com.jarvis.ai

import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.provider.AlarmClock

private var torchOn = false

private val appAliases = mapOf(
    "ютуб" to "youtube", "ютьюб" to "youtube",
    "телеграм" to "telegram", "телега" to "telegram",
    "ватсап" to "whatsapp", "вацап" to "whatsapp",
    "хром" to "chrome", "браузер" to "chrome",
    "карты" to "maps", "вконтакте" to "vk", "вк" to "vk",
    "почта" to "gmail", "калькулятор" to "calculator"
)

private fun go(context: Context, intent: Intent) {
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(intent)
}

private fun openApp(context: Context, rawName: String): String {
    val name = rawName.replace("приложение", "").trim()
    if (name.isEmpty()) return "Что открыть, сэр?"

    val alias = appAliases.entries.firstOrNull { name.contains(it.key) }?.value
    val pm = context.packageManager
    val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)

    val match = pm.queryIntentActivities(launcher, 0).firstOrNull {
        val label = it.loadLabel(pm).toString().lowercase()
        label.contains(name) || (alias != null && label.contains(alias))
    } ?: return "Приложение $name не найдено"

    val intent = pm.getLaunchIntentForPackage(match.activityInfo.packageName)
        ?: return "Не могу открыть $name"
    go(context, intent)
    return "Открываю $name"
}

private fun torch(context: Context, on: Boolean?): String {
    return try {
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val id = cm.cameraIdList.firstOrNull {
            cm.getCameraCharacteristics(it)
                .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        } ?: return "Вспышка не найдена"
        torchOn = on ?: !torchOn
        cm.setTorchMode(id, torchOn)
        if (torchOn) "Фонарик включён" else "Фонарик выключен"
    } catch (e: Exception) {
        "Не получилось включить фонарик"
    }
}

private fun setAlarm(context: Context, t: String): String {
    val m = Regex("""(\d{1,2})(?:[:.\s](\d{2}))?""")
        .find(t.substringAfter("будильник"))
        ?: return "Назовите время цифрами, сэр"
    var h = m.groupValues[1].toInt()
    val min = m.groupValues[2].ifEmpty { "0" }.toInt()
    if ((t.contains("вечера") || t.contains("дня")) && h < 12) h += 12
    if (h > 23 || min > 59) return "Не понял время"

    go(
        context,
        Intent(AlarmClock.ACTION_SET_ALARM)
            .putExtra(AlarmClock.EXTRA_HOUR, h)
            .putExtra(AlarmClock.EXTRA_MINUTES, min)
            .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
    )
    return "Будильник на %d:%02d".format(h, min)
}

private fun setTimer(context: Context, t: String): String {
    val m = Regex("""(\d+)\s*(секунд|минут|час)""").find(t)
        ?: return "На сколько таймер, сэр?"
    val n = m.groupValues[1].toInt()
    val sec = when (m.groupValues[2]) {
        "секунд" -> n
        "минут" -> n * 60
        else -> n * 3600
    }
    go(
        context,
        Intent(AlarmClock.ACTION_SET_TIMER)
            .putExtra(AlarmClock.EXTRA_LENGTH, sec)
            .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
    )
    return "Таймер запущен"
}

fun runCommand(context: Context, text: String, onAnswer: (String) -> Unit) {
    val t = text.lowercase().trim()
    timeDateReply(t)?.let { onAnswer(it); return }
    if (isWeatherQuery(t)) { weatherAsync(onAnswer); return }
    val ytSearch = Regex("""(?:включи|найди|поставь|поищи)\s+(.+?)\s+(?:на|в)\s+ютуб""").find(t)

    val reply: String? = try {
        when {
            t.contains("фонар") -> torch(
                context,
                when {
                    t.contains("выключ") || t.contains("выруб") || t.contains("погас") -> false
                    t.contains("включ") || t.contains("зажг") -> true
                    else -> null
                }
            )
            t.contains("будильник") -> setAlarm(context, t)
            t.contains("таймер") -> setTimer(context, t)
            ytSearch != null -> {
                val q = ytSearch.groupValues[1]
                go(
                    context,
                    Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode(q))
                    )
                )
                "Ищу на ютубе: $q"
            }
            t.split(" ", ",").any { it == "позвони" || it == "звони" || it == "набери" || it == "перезвони" } -> {
                val digits = t.filter { it.isDigit() }
                if (digits.isEmpty()) {
                    callByName(context, t)
                } else {
                    go(context, Intent(Intent.ACTION_DIAL, Uri.parse("tel:$digits")))
                    "Набираю номер"
                }
            }
            t.contains("открой") -> openApp(context, t.substringAfter("открой"))
            t.contains("запусти") -> openApp(context, t.substringAfter("запусти"))
            t.contains("загугли") || t.contains("найди") || t.contains("поищи") -> {
                val q = t.substringAfter("загугли").substringAfter("найди").substringAfter("поищи").trim()
                go(context, Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, q))
                "Ищу: $q"
            }
            else -> mediaCommand(context, t)
        }
    } catch (e: Exception) {
        "Не удалось выполнить команду"
    }

    if (reply != null) onAnswer(reply) else askGiga(context, text, onAnswer)
}
