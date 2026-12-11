package com.nmaclean.minimaltv

import java.util.Locale
import kotlin.random.Random

enum class MoviePickerSeasonTheme(
    val id: String,
    val label: String,
    val screenTitle: String
) {
    CHRISTMAS("christmas", "Christmas", "Christmas Movie Picker"),
    HALLOWEEN("halloween", "Halloween", "Halloween Movie Picker"),
    FAMILY_NIGHT("family", "Family Night", "Family Night Movie Picker"),
    DATE_NIGHT("romance", "Date Night", "Date Night Movie Picker"),
    SCI_FI("sci-fi", "Sci-Fi", "Sci-Fi Movie Picker"),
    COMEDY("comedy", "Comedy", "Comedy Movie Picker"),
    ACTION("action", "Action", "Action Movie Picker"),
    ALL("all", "All Movies", "Movie Picker");

    companion object {
        fun fromId(id: String?): MoviePickerSeasonTheme =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: CHRISTMAS
    }
}

enum class MoviePickerFilter(val label: String) {
    ALL("All"),
    LATEST("Latest"),
    FAMILY("Family"),
    COMEDY("Comedy"),
    CLASSIC("Classic"),
    UNDER_90M("Under 90m"),
    UNWATCHED("Unwatched"),
    NOT_IN_JELLYFIN("Not in Jellyfin")
}

data class MoviePickerItem(
    val id: String,
    val title: String,
    val year: Int? = null,
    val runtimeMinutes: Int? = null,
    val overview: String = "",
    val posterUrl: String? = null,
    val genres: List<String> = emptyList(),
    val watched: Boolean = false,
    val source: String = "jellyfin",
    val jellyfinId: String? = null
) {
    val isInJellyfin: Boolean
        get() = source.equals("jellyfin", ignoreCase = true)

    fun matchesFilter(filter: MoviePickerFilter): Boolean = when (filter) {
        MoviePickerFilter.ALL -> true
        MoviePickerFilter.LATEST -> year != null && year >= 2020
        MoviePickerFilter.FAMILY -> genres.any {
            val g = it.lowercase(Locale.US)
            g.contains("family") || g.contains("animation") || g.contains("kids")
        }
        MoviePickerFilter.COMEDY -> genres.any {
            it.lowercase(Locale.US).contains("comedy")
        }
        MoviePickerFilter.CLASSIC -> (year != null && year < 2000) || genres.any {
            it.lowercase(Locale.US).contains("classic")
        }
        MoviePickerFilter.UNDER_90M -> runtimeMinutes != null && runtimeMinutes in 1..90
        MoviePickerFilter.UNWATCHED -> !watched
        MoviePickerFilter.NOT_IN_JELLYFIN -> !isInJellyfin
    }
}

object MoviePicker {
    const val DEFAULT_SEASON_THEME = "christmas"
    const val DEFAULT_SEASON_TITLE = "Christmas Movie Picker"

    fun filterMovies(
        movies: List<MoviePickerItem>,
        filter: MoviePickerFilter
    ): List<MoviePickerItem> = movies.filter { it.matchesFilter(filter) }

    fun pickRandomMovie(
        movies: List<MoviePickerItem>,
        filter: MoviePickerFilter,
        currentMovieId: String? = null,
        random: Random = Random.Default
    ): MoviePickerItem? {
        val matching = filterMovies(movies, filter)
        if (matching.isEmpty()) return null
        if (matching.size == 1) return matching.first()
        val candidates = if (currentMovieId != null) {
            matching.filter { it.id != currentMovieId }.ifEmpty { matching }
        } else {
            matching
        }
        // Prefer newer Jellyfin movies unless the user explicitly chose Classic.
        val weights = candidates.map { movie ->
            val jellyfinBoost = if (movie.isInJellyfin) 2.0 else 1.0
            val recencyBoost = if (filter == MoviePickerFilter.CLASSIC) {
                1.0
            } else {
                when {
                    (movie.year ?: 0) >= 2020 -> 3.0
                    (movie.year ?: 0) >= 2010 -> 2.0
                    (movie.year ?: 0) >= 2000 -> 1.3
                    else -> 1.0
                }
            }
            jellyfinBoost * recencyBoost
        }
        val totalWeight = weights.sum()
        var target = random.nextDouble() * totalWeight
        for (i in candidates.indices) {
            target -= weights[i]
            if (target <= 0.0) return candidates[i]
        }
        return candidates.last()
    }
}
