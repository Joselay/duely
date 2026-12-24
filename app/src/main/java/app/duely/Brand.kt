package app.duely

import java.text.BreakIterator

enum class Brand(val title: String) {
    CUSTOM(""),
    SPOTIFY("Spotify"),
    NETFLIX("Netflix"),
    FIGMA("Figma"),
    DROPBOX("Dropbox"),
    NOTION("Notion"),
    GOOGLE_ONE("Google One"),
    YOUTUBE("YouTube Premium"),
    ICLOUD("iCloud+"),
    CHATGPT("ChatGPT"),
}

fun initialOf(name: String): String {
    val text = name.trim()
    if (text.isEmpty()) return "+"
    val letters = BreakIterator.getCharacterInstance().apply { setText(text) }
    return text.substring(0, letters.next()).uppercase()
}
