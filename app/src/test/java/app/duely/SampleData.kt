package app.duely

import java.time.LocalDate

fun sampleSubscriptions(): List<Subscription> {
    fun sub(name: String, cents: Long, start: String, cycle: Cycle = Cycle.MONTHLY) =
        Subscription(name.lowercase(), name, Brand.CUSTOM, cents, LocalDate.parse(start), cycle)

    return listOf(
        sub("Notion", 1200, "2026-03-02"),
        sub("Google One", 299, "2026-10-06"),
        sub("Spotify", 1299, "2026-01-18"),
        sub("Figma", 1600, "2026-05-21"),
        sub("Dropbox", 1199, "2026-08-24"),
        sub("Netflix", 1799, "2026-01-28"),
        sub("YouTube Premium", 13999, "2026-02-12", Cycle.YEARLY),
    )
}
