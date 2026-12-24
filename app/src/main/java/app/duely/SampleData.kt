package app.duely

import java.time.LocalDate

fun sampleSubscriptions(): List<Subscription> {
    fun sub(name: String, brand: Brand, cents: Long, start: String, cycle: Cycle = Cycle.MONTHLY) =
        Subscription(brand.name.lowercase(), name, brand, cents, LocalDate.parse(start), cycle)

    return listOf(
        sub("Notion", Brand.NOTION, 1200, "2026-03-02"),
        sub("Google One", Brand.GOOGLE_ONE, 299, "2026-10-06"),
        sub("Spotify", Brand.SPOTIFY, 1299, "2026-01-18"),
        sub("Figma", Brand.FIGMA, 1600, "2027-01-21"),
        sub("Dropbox", Brand.DROPBOX, 1199, "2026-08-24"),
        sub("Netflix", Brand.NETFLIX, 1799, "2026-01-28"),
        sub("YouTube Premium", Brand.YOUTUBE, 13999, "2026-02-12", Cycle.YEARLY),
    )
}
