package com.jarvis.ai

private val history = mutableListOf<Pair<String, String>>()

fun historySnapshot(): List<Pair<String, String>> =
    synchronized(history) { history.toList() }

fun rememberTurn(user: String, assistant: String) {
    synchronized(history) {
        history.add("user" to user)
        history.add("assistant" to assistant)
        while (history.size > 12) history.removeAt(0)
    }
}

fun clearHistory() {
    synchronized(history) { history.clear() }
}
