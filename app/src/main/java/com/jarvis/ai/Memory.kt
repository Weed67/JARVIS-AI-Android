package com.jarvis.ai

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

private const val MEMORY_PREFS = "jarvis_memory"
private const val MEMORY_KEY = "conversation_history"
private const val MAX_HISTORY = 20

private val history = mutableListOf<Pair<String, String>>()
private var memoryInitialized = false
private var memoryContext: Context? = null

fun initializeMemory(context: Context) {
    synchronized(history) {
        if (memoryInitialized) return

        memoryContext = context.applicationContext
        val prefs = memoryContext!!
            .getSharedPreferences(MEMORY_PREFS, Context.MODE_PRIVATE)

        try {
            val saved = JSONArray(prefs.getString(MEMORY_KEY, "[]"))
            for (i in 0 until saved.length()) {
                val item = saved.getJSONObject(i)
                history.add(
                    item.getString("role") to item.getString("content")
                )
            }
        } catch (_: Exception) {
            history.clear()
        }

        while (history.size > MAX_HISTORY) {
            history.removeAt(0)
        }

        memoryInitialized = true
    }
}

fun historySnapshot(): List<Pair<String, String>> =
    synchronized(history) { history.toList() }

fun rememberTurn(user: String, assistant: String) {
    synchronized(history) {
        history.add("user" to user)
        history.add("assistant" to assistant)

        while (history.size > MAX_HISTORY) {
            history.removeAt(0)
        }

        val json = JSONArray()
        history.forEach { (role, content) ->
            json.put(
                JSONObject()
                    .put("role", role)
                    .put("content", content)
            )
        }

        memoryContext?.getSharedPreferences(
            MEMORY_PREFS,
            Context.MODE_PRIVATE
        )?.edit()?.putString(MEMORY_KEY, json.toString())?.apply()
    }
}

fun clearHistory() {
    synchronized(history) {
        history.clear()
        memoryContext?.getSharedPreferences(
            MEMORY_PREFS,
            Context.MODE_PRIVATE
        )?.edit()?.remove(MEMORY_KEY)?.apply()
    }
}
