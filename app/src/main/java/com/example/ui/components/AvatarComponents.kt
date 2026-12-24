package com.example.ui.components

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.min

private const val AVATAR_TAG = "AvatarHelper"
private const val TARGET_AVATAR_PX = 160
private const val MAX_BASE64_CHARS = 26000

enum class AvatarPreset(
    val key: String,
    val emoji: String,
    val labelFr: String
) {
    SUN("SUN", "☀️", "Soleil"),
    CROWN("CROWN", "👑", "Couronne"),
    ENERGY("ENERGY", "🔥", "Énergie"),
    TECH("TECH", "🚀", "Tech"),
    GLOBE("GLOBE", "🌍", "Afrique"),
    CULTURE("CULTURE", "🥁", "Culture");

    companion object {
        fun fromKey(raw: String?): AvatarPreset? =
            entries.firstOrNull { it.key == raw?.uppercase() }
    }
}

suspend fun encodeProfilePhotoToBase64(
    contentResolver: ContentResolver,
    uri: Uri
): String? = withContext(Dispatchers.IO) {
    try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        val maxSource = 512
        var sampleSize = 1
        while (bounds.outWidth / sampleSize > maxSource ||
            bounds.outHeight / sampleSize > maxSource
        ) {
            sampleSize *= 2
        }
        val decoded = contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, BitmapFactory.Options().apply {
                inSampleSize = sampleSize
            })
        } ?: return@withContext null

        val side = min(decoded.width, decoded.height).coerceAtLeast(1)
        val xOffset = ((decoded.width - side) / 2).coerceAtLeast(0)
        val yOffset = ((decoded.height - side) / 2).coerceAtLeast(0)
        val cropped = Bitmap.createBitmap(decoded, xOffset, yOffset, side, side)
        val scaled = Bitmap.createScaledBitmap(cropped, TARGET_AVATAR_PX, TARGET_AVATAR_PX, true)

        var quality = 78
        var encoded: String? = null
        while (quality >= 35) {
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
            val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            if (b64.length <= MAX_BASE64_CHARS) {
                encoded = b64
                break
            }
            quality -= 10
        }

        if (cropped !== decoded) cropped.recycle()
        if (scaled !== cropped) scaled.recycle()
        decoded.recycle()
        encoded
    } catch (e: Exception) {
        Log.e(AVATAR_TAG, "Failed to encode profile photo", e)
        null
    }
}

@Composable
fun UserAvatar(
    displayName: String,
    photoData: String,
    avatarKey: String,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier,
    contentDescription: String? = "Avatar de $displayName",
    onClick: (() -> Unit)? = null
) {
    val bitmap = remember(photoData) {
        if (photoData.isBlank()) null
        else try {
            val bytes = Base64.decode(photoData, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        } catch (_: Exception) {
            null
        }
    }

    val preset = remember(avatarKey) { AvatarPreset.fromKey(avatarKey) }
    val initials = remember(displayName) {
        displayName.trim()
            .split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifBlank { "AC" }
    }

    val gradient = when (preset) {
        AvatarPreset.SUN -> Brush.linearGradient(
            listOf(MaterialTheme.colorScheme.secondary, MaterialTheme.colorScheme.primary)
        )
        AvatarPreset.CROWN -> Brush.linearGradient(
            listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary)
        )
        AvatarPreset.ENERGY -> Brush.linearGradient(
            listOf(MaterialTheme.colorScheme.error, MaterialTheme.colorScheme.secondary)
        )
        AvatarPreset.TECH -> Brush.linearGradient(
            listOf(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.secondaryContainer)
        )
        AvatarPreset.GLOBE -> Brush.linearGradient(
            listOf(MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.secondary)
        )
        AvatarPreset.CULTURE -> Brush.linearGradient(
            listOf(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.tertiaryContainer)
        )
        null -> Brush.linearGradient(
            listOf(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.secondaryContainer)
        )
    }

    val clickModifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier

    Surface(
        shape = CircleShape,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .then(clickModifier)
    ) {
        when {
            bitmap != null -> {
                Image(
                    bitmap = bitmap,
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            preset != null -> {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .background(gradient)
                ) {
                    Text(
                        text = preset.emoji,
                        fontSize = (size.value * 0.46f).sp
                    )
                }
            }
            else -> {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .background(gradient)
                ) {
                    Text(
                        text = initials,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = (size.value * 0.34f).sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }
    }
}
