package app.duely

import java.text.BreakIterator

enum class Brand(val title: String) {
    CUSTOM(""),
    NAME_COM("name.com"),
}

fun initialOf(name: String): String {
    val text = name.trim()
    if (text.isEmpty()) return "+"
    val letters = BreakIterator.getCharacterInstance().apply { setText(text) }
    return text.substring(0, letters.next()).uppercase()
}
