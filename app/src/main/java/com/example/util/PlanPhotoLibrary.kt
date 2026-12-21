package com.example.util

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.RestaurantMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.EmeraldDarkText

data class PlanPhotoAsset(
    val key: String,
    val label: String,
    @DrawableRes val resId: Int
)

/**
 * Single source of truth for bundled Tiffin Plan photos.
 * To add more photos in future: drop a drawable into res/drawable/plan_photo_*.jpg
 * and append one entry to [items].
 */
object PlanPhotoLibrary {
    const val KEY_PREFIX = "res:"

    val items: List<PlanPhotoAsset> = listOf(
        PlanPhotoAsset(
            key = "plan_photo_classic_tiffin",
            label = "Classic Aloo Gobhi",
            resId = R.drawable.plan_photo_classic_tiffin
        ),
        PlanPhotoAsset(
            key = "plan_photo_bhindi_tiffin",
            label = "Bhindi Dal Roti",
            resId = R.drawable.plan_photo_bhindi_tiffin
        ),
        PlanPhotoAsset(
            key = "plan_photo_deluxe_thali",
            label = "Deluxe Veg Thali",
            resId = R.drawable.plan_photo_deluxe_thali
        ),
        PlanPhotoAsset(
            key = "plan_photo_litti_chokha",
            label = "Litti Chokha",
            resId = R.drawable.plan_photo_litti_chokha
        ),
        PlanPhotoAsset(
            key = "plan_photo_dal_chawal_gobhi",
            label = "Dal Chawal Tiffin",
            resId = R.drawable.plan_photo_dal_chawal_gobhi
        )
    )

    fun normalizeKey(value: String): String =
        value.trim().removePrefix(KEY_PREFIX).trim()

    @DrawableRes
    fun resolveResId(photoKeyOrUrl: String): Int? {
        val clean = normalizeKey(photoKeyOrUrl)
        if (clean.isEmpty()) return null
        return items.firstOrNull { it.key.equals(clean, ignoreCase = true) }?.resId
    }

    fun isRemoteUrl(value: String): Boolean {
        val trimmed = value.trim()
        return trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
    }

    fun isValidStoredValue(value: String): Boolean =
        resolveResId(value) != null || isRemoteUrl(value)
}

@Composable
fun PlanPhotoImage(
    photoValue: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    showPlaceholderLabel: Boolean = false
) {
    val resId = PlanPhotoLibrary.resolveResId(photoValue)
    when {
        resId != null -> Image(
            painter = painterResource(id = resId),
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier.fillMaxSize()
        )
        PlanPhotoLibrary.isRemoteUrl(photoValue) -> AsyncImage(
            model = photoValue.trim(),
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier.fillMaxSize()
        )
        else -> Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.RestaurantMenu,
                contentDescription = null,
                tint = EmeraldDarkText,
                modifier = Modifier.size(if (showPlaceholderLabel) 34.dp else 24.dp)
            )
            if (showPlaceholderLabel) {
                Text(
                    text = "Fresh Home-Style Tiffin",
                    style = MaterialTheme.typography.labelSmall,
                    color = EmeraldDarkText
                )
            }
        }
    }
}
