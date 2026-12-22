package com.example.util

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.HairlineCard

/**
 * Persists app theme choice. Defaults strictly to Light Mode (false).
 */
object ThemePrefs {
    private const val PREFS_NAME = "balaji_theme_prefs"
    private const val KEY_DARK_MODE = "is_dark_mode"

    fun isDarkMode(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_DARK_MODE, false)

    fun setDarkMode(context: Context, dark: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_DARK_MODE, dark)
            .apply()
    }
}

/**
 * Shared support contact details (WhatsApp only for phone number + Email).
 */
object SupportConstants {
    const val WHATSAPP_DISPLAY = "7728982902 (WhatsApp Only)"
    const val WHATSAPP_DIGITS = "917728982902"
    const val WHATSAPP_RAW = "7728982902"
    const val SUPPORT_EMAIL = "vijaykumawat772787@gmail.com"
}

data class ThemeController(
    val isDarkMode: Boolean,
    val onSetDarkMode: (Boolean) -> Unit
)

val LocalThemeController = compositionLocalOf<ThemeController?> { null }

@Composable
fun ThemeModeToggleCard(modifier: Modifier = Modifier) {
    val controller = LocalThemeController.current ?: return
    val isDark = controller.isDarkMode
    HairlineCard(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = if (isDark) Icons.Outlined.DarkMode else Icons.Outlined.LightMode,
                contentDescription = if (isDark) "Dark Mode" else "Light Mode",
                tint = MaterialTheme.colorScheme.primary
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isDark) "Dark Mode" else "Light Mode",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "App appearance (Default: Light Mode)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = isDark,
                onCheckedChange = { controller.onSetDarkMode(it) },
                modifier = Modifier.testTag("theme_mode_switch")
            )
        }
    }
}
