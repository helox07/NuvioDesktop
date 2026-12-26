package com.nuvio.app.features.details.components

import com.nuvio.app.features.details.MetaExternalRating
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ImdbLinksTest {
    @Test
    fun titleIdsCannotChangeTheDestinationHost() {
        assertEquals("tt1234567", exactImdbId("tt1234567:1:2"))
        assertNull(exactImdbId("https://example.org/tt1234567"))
        assertNull(exactImdbId("tt1234567/../../"))
    }

    @Test
    fun metadataMustMatchTheRequestedTitleAndRatingRange() {
        assertEquals("8.4", parseImdbMetadata("""{"meta":{"id":"tt1234567","imdbRating":"8.4"}}""", "tt1234567"))
        assertNull(parseImdbMetadata("""{"meta":{"id":"tt7654321","imdbRating":"8.4"}}""", "tt1234567"))
        assertNull(parseImdbMetadata("""{"meta":{"id":"tt1234567","imdbRating":"11"}}""", "tt1234567"))
    }

    @Test
    fun fallbackDoesNotOverwriteProviderRatingsUntilRefreshed() {
        val ratings = listOf(MetaExternalRating("imdb", 7.0), MetaExternalRating("tmdb", 6.0))
        assertEquals(ratings, ratings.withFreshImdb(ImdbTitle("tt1234567", "8.4")))
        val fresh = ratings.withFreshImdb(ImdbTitle("tt1234567", "8.4", true))
        assertEquals(8.4, fresh[0].value)
        assertEquals(ratings[1], fresh[1])
    }
}
