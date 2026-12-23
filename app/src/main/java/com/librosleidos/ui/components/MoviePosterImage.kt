package com.librosleidos.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import com.librosleidos.domain.model.isAllowedPosterUrl

/**
 * A movie poster via Coil's [AsyncImage] (metadata-proxy D16). Only a URL that
 * passes [isAllowedPosterUrl] reaches Coil; anything else, and any load
 * failure, renders a plain placeholder and builds no image request. Pass a
 * `null` [contentDescription] where the surrounding text already announces the
 * movie (the list). The caller fixes the size through [modifier].
 */
@Composable
fun MoviePosterImage(
    posterUrl: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier
) {
    val placeholder = ColorPainter(MaterialTheme.colorScheme.surfaceVariant)
    if (isAllowedPosterUrl(posterUrl)) {
        AsyncImage(
            model = posterUrl,
            contentDescription = contentDescription,
            modifier = modifier,
            placeholder = placeholder,
            error = placeholder,
            contentScale = ContentScale.Crop
        )
    } else {
        Box(modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant))
    }
}
