package com.aviel.hometasks.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aviel.hometasks.data.Repo
import com.aviel.hometasks.util.ImageUtils

/**
 * תמונת פרופיל עגולה. אם אין תמונה — עיגול בצבע האישי עם האות הראשונה.
 */
@Composable
fun MemberAvatar(
    repo: Repo,
    memberId: String,
    name: String,
    photoId: String,
    size: Dp = 44.dp,
    ring: Boolean = false
) {
    val tint = memberColor(memberId)
    var bitmap by remember(photoId) { mutableStateOf<Bitmap?>(PhotoCache.get(photoId)) }

    LaunchedEffect(photoId) {
        if (photoId.isNotEmpty() && bitmap == null) {
            repo.loadPhoto(photoId) { data ->
                if (data != null) {
                    ImageUtils.base64ToBitmap(data)?.let {
                        PhotoCache.put(photoId, it)
                        bitmap = it
                    }
                }
            }
        }
    }

    val base = Modifier
        .size(size)
        .clip(CircleShape)
        .then(
            if (ring) Modifier.border(3.dp, tint, CircleShape)
            else Modifier
        )

    Box(
        base.background(if (bitmap == null) tint.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(size).clip(CircleShape)
            )
        } else {
            Text(
                name.trim().take(1).ifEmpty { "?" },
                color = tint,
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.42f).sp
            )
        }
    }
}
