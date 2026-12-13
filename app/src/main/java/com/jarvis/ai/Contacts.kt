package com.jarvis.ai

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds.Phone

private data class Hit(val name: String, val number: String, val type: Int)

private val triggers = setOf("позвони", "звони", "набери", "перезвони")

private val filler = setOf(
    "пожалуйста", "джарвис", "срочно", "контакту", "контакт",
    "абоненту", "абонент", "номеру"
)

private fun words(s: String): List<String> =
    s.lowercase()
        .replace('ё', 'е')
        .map { if (it.isLetterOrDigit()) it else ' ' }
        .joinToString("")
        .split(" ")
        .filter { it.isNotEmpty() }

private fun stem(word: String): String =
    if (word.length >= 4) word.dropLast(1) else word

fun callByName(context: Context, text: String): String {
    if (context.checkSelfPermission(Manifest.permission.READ_CONTACTS)
        != PackageManager.PERMISSION_GRANTED
    ) {
        return "Нет доступа к контактам. Разрешите его в настройках приложения"
    }

    val all = words(text)
    val idx = all.indexOfFirst { it in triggers }
    val queryStems = all.drop(idx + 1)
        .filter { it.length > 2 && it !in filler }
        .map { stem(it) }
    if (queryStems.isEmpty()) return "Кому позвонить, сэр?"

    val hits = mutableListOf<Hit>()
    var total = 0

    context.contentResolver.query(
        Phone.CONTENT_URI,
        arrayOf(Phone.DISPLAY_NAME, Phone.NUMBER, Phone.TYPE),
        null, null, null
    )?.use { c ->
        while (c.moveToNext()) {
            total++
            val name = c.getString(0) ?: continue
            val number = c.getString(1) ?: continue
            val type = c.getInt(2)
            val nameWords = words(name)
            if (queryStems.all { q -> nameWords.any { it.startsWith(q) } }) {
                hits.add(Hit(name, number, type))
            }
        }
    }

    if (total == 0) {
        return "Телефон не отдаёт контакты. Проверьте разрешение Контакты для JARVIS"
    }

    val names = hits.map { it.name }.distinct()
    if (names.isEmpty()) return "Контакт не найден среди $total номеров"
    if (names.size > 1) {
        return "Нашёл несколько: " + names.take(3).joinToString(", ") + ". Назовите точнее"
    }

    val chosen = hits.firstOrNull { it.type == Phone.TYPE_MOBILE } ?: hits.first()
    val clean = chosen.number.filter { it.isDigit() || it == '+' }

    val canCall = context.checkSelfPermission(Manifest.permission.CALL_PHONE) ==
        PackageManager.PERMISSION_GRANTED
    val intent = Intent(
        if (canCall) Intent.ACTION_CALL else Intent.ACTION_DIAL,
        Uri.parse("tel:$clean")
    )
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(intent)
    return "Звоню: ${chosen.name}"
}
