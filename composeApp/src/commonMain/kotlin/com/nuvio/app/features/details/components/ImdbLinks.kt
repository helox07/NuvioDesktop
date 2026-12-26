package com.nuvio.app.features.details.components

import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.app.features.details.MetaDetails
import com.nuvio.app.features.details.MetaDetailsRepository
import com.nuvio.app.features.details.MetaExternalRating
import com.nuvio.app.features.home.MetaPreview
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.custom_rating_imdb
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.translate
import org.jetbrains.compose.resources.painterResource

internal data class ImdbTitle(val id: String?, val rating: String?, val refreshed: Boolean = false)
internal val LocalImdbTitle = staticCompositionLocalOf { ImdbTitle(null, null) }

internal fun exactImdbId(value: String?): String? =
    value?.substringBefore(':')?.takeIf { it.matches(Regex("tt[0-9]{5,12}")) }

internal fun parseImdbMetadata(body: String, expectedId: String): String? {
    val meta = Json.parseToJsonElement(body).jsonObject["meta"]?.jsonObject ?: return null
    if (meta["id"]?.jsonPrimitive?.content != expectedId) return null
    val rating = meta["imdbRating"]?.jsonPrimitive?.contentOrNull?.toDoubleOrNull() ?: return null
    return rating.takeIf { it.isFinite() && it > 0.0 && it <= 10.0 }?.let(::formatOneDecimal)
}

private suspend fun fetchImdbRating(id: String, type: String): String? {
    val mediaType = if (type.lowercase() in listOf("series", "tv", "anime")) "series" else "movie"
    return try {
        val response = com.nuvio.app.features.addons.httpRequestRaw(
            method = "GET", url = "https://v3-cinemeta.strem.io/meta/$mediaType/$id.json",
            headers = mapOf("Cache-Control" to "no-cache"), body = "",
        )
        if (response.status == 200) parseImdbMetadata(response.body, id) else null
    } catch (cancelled: kotlinx.coroutines.CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }
}

@Composable
internal fun rememberImdbTitle(id: String, type: String, explicitId: String? = null, fallback: String? = null): ImdbTitle {
    val initialId = exactImdbId(explicitId) ?: exactImdbId(id)
    var result by remember(id, type, explicitId) { mutableStateOf(ImdbTitle(initialId, fallback)) }
    LaunchedEffect(id, type, explicitId) {
        val resolvedId = initialId ?: try {
            val details = MetaDetailsRepository.fetch(type, id)
            exactImdbId(details?.imdbId) ?: exactImdbId(details?.id)
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
        if (resolvedId != null) {
            result = result.copy(id = resolvedId)
            val fresh = fetchImdbRating(resolvedId, type)
            if (fresh != null) result = ImdbTitle(resolvedId, fresh, true)
        }
    }
    return result
}

internal fun List<MetaExternalRating>.withFreshImdb(title: ImdbTitle): List<MetaExternalRating> {
    val value = title.rating?.toDoubleOrNull()?.takeIf { title.refreshed } ?: return this
    return map { if (it.source == "imdb") it.copy(value = value) else it }
}

@Composable
internal fun imdbLinkModifier(title: ImdbTitle = LocalImdbTitle.current): Modifier {
    val uriHandler = LocalUriHandler.current
    val id = exactImdbId(title.id) ?: return Modifier
    return Modifier
        .clip(RoundedCornerShape(4.dp))
        .pointerHoverIcon(PointerIcon.Hand)
        .clickable(role = Role.Button, onClickLabel = "Open IMDb title") {
            try { uriHandler.openUri("https://www.imdb.com/title/$id/") } catch (_: Exception) { }
        }
        .semantics { contentDescription = "IMDb${title.rating?.let { " rating $it out of 10" } ?: ""}. Open title on IMDb." }
        .padding(horizontal = 2.dp, vertical = 3.dp)
}

@Composable
internal fun CrispImdbBadge() {
    val painter = painterResource(Res.drawable.custom_rating_imdb)
    // The supplied image has transparent padding. Render the same complete logo crop as the original patch.
    Canvas(Modifier.size(32.dp, 16.dp).clipToBounds().semantics { contentDescription = "IMDb" }) {
        val scale = size.width / 2308f
        translate(left = -346f * scale, top = (size.height - 1108f * scale) / 2f - 446f * scale) {
            with(painter) { draw(Size(3000f * scale, 2000f * scale)) }
        }
    }
}
