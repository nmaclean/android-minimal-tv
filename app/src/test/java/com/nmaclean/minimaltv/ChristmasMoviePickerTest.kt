package com.nmaclean.minimaltv

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ChristmasMoviePickerTest {

    private val sampleMovies = listOf(
        MoviePickerItem(
            id = "1",
            title = "Elf",
            year = 2003,
            runtimeMinutes = 97,
            genres = listOf("Comedy", "Family"),
            watched = true,
            source = "jellyfin",
            jellyfinId = "jf-1"
        ),
        MoviePickerItem(
            id = "2",
            title = "Home Alone",
            year = 1990,
            runtimeMinutes = 103,
            genres = listOf("Comedy", "Family"),
            watched = false,
            source = "jellyfin",
            jellyfinId = "jf-2"
        ),
        MoviePickerItem(
            id = "3",
            title = "A Charlie Brown Christmas",
            year = 1965,
            runtimeMinutes = 25,
            genres = listOf("Animation", "Family"),
            watched = false,
            source = "jellyfin",
            jellyfinId = "jf-3"
        ),
        MoviePickerItem(
            id = "4",
            title = "The Holdovers",
            year = 2023,
            runtimeMinutes = 133,
            genres = listOf("Comedy", "Drama"),
            watched = false,
            source = "jellyseerr"
        )
    )

    @Test
    fun filterMovies_filtersEachCategoryCorrectly() {
        assertEquals(4, MoviePicker.filterMovies(sampleMovies, MoviePickerFilter.ALL).size)
        assertEquals(listOf("1", "2", "3"), MoviePicker.filterMovies(sampleMovies, MoviePickerFilter.FAMILY).map { it.id })
        assertEquals(listOf("1", "2", "4"), MoviePicker.filterMovies(sampleMovies, MoviePickerFilter.COMEDY).map { it.id })
        assertEquals(listOf("2", "3"), MoviePicker.filterMovies(sampleMovies, MoviePickerFilter.CLASSIC).map { it.id })
        assertEquals(listOf("3"), MoviePicker.filterMovies(sampleMovies, MoviePickerFilter.UNDER_90M).map { it.id })
        assertEquals(listOf("2", "3", "4"), MoviePicker.filterMovies(sampleMovies, MoviePickerFilter.UNWATCHED).map { it.id })
    }

    @Test
    fun pickRandomMovie_avoidsRepeatingCurrentMovieWhenMultipleMatch() {
        val picked = MoviePicker.pickRandomMovie(
            movies = sampleMovies,
            filter = MoviePickerFilter.CLASSIC,
            currentMovieId = "2",
            random = Random(42)
        )
        assertNotNull(picked)
        assertNotEquals("2", picked!!.id)
    }

    @Test
    fun pickRandomMovie_returnsNullWhenNoMatch() {
        val picked = MoviePicker.pickRandomMovie(
            movies = emptyList(),
            filter = MoviePickerFilter.ALL
        )
        assertNull(picked)
    }

    @Test
    fun parseMoviePickerMovies_parsesJellyfinAndSuggestionItems() {
        val json = """
            {
              "movies": [
                {
                  "id": "jf-10",
                  "title": "Klaus",
                  "year": 2019,
                  "runtimeMinutes": 96,
                  "overview": "A simple act of kindness.",
                  "posterUrl": "/api/movie-picker/poster/jf-10",
                  "genres": ["Animation", "Family", "Comedy"],
                  "watched": false,
                  "source": "jellyfin",
                  "jellyfinId": "jf-10"
                },
                {
                  "id": "tmdb-99",
                  "title": "The Polar Express",
                  "year": 2004,
                  "runtime": 100,
                  "overview": "A magical train ride.",
                  "genres": ["Family"],
                  "watched": false,
                  "source": "jellyseerr"
                }
              ]
            }
        """.trimIndent()

        val parsed = HomeApiManager.parseMoviePickerMovies(JSONObject(json))
        assertEquals(2, parsed.size)
        assertTrue(parsed[0].isInJellyfin)
        assertEquals("jf-10", parsed[0].jellyfinId)
        assertEquals(listOf("Animation", "Family", "Comedy"), parsed[0].genres)
        assertFalse(parsed[1].isInJellyfin)
        assertEquals(100, parsed[1].runtimeMinutes)
    }
}
