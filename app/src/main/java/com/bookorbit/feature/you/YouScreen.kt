package com.bookorbit.feature.you

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bookorbit.BuildConfig
import com.bookorbit.R
import com.bookorbit.core.model.AuthUser
import com.bookorbit.feature.main.NavItem
import com.bookorbit.feature.main.icon
import com.bookorbit.feature.main.labelRes
import com.bookorbit.ui.components.OrbitCard

private const val SOURCE_URL = "https://github.com/SterlingSnead/bookorbit-android"

/** The More tab: who's signed in, every screen that isn't in the bottom bar, settings and sign out. */
@Composable
fun YouScreen(
    user: AuthUser,
    serverVersion: String?,
    updateAvailable: Boolean,
    latestVersion: String?,
    /** The screens that aren't in the bottom bar, so they can still be opened from here. */
    unpinned: List<NavItem>,
    serverHost: String?,
    onOpen: (NavItem) -> Unit,
    onSignOut: () -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        OrbitCard(Modifier.padding(top = 4.dp)) {
            Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                val name = user.name ?: user.username
                Box(
                    Modifier.size(56.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        name.split(' ').filter { it.isNotBlank() }.take(2).joinToString("") { it.take(1).uppercase() },
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                }
                Column(Modifier.padding(start = 16.dp)) {
                    Text(name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    user.email?.let {
                        Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        val tiles = unpinned.filter { it != NavItem.SETTINGS }
        tiles.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { item -> Tile(item.icon(), stringResource(item.tileLabel()), Modifier.weight(1f)) { onOpen(item) } }
            }
        }

        OrbitCard(Modifier.padding(top = 20.dp)) {
            if (NavItem.SETTINGS in unpinned) {
                LinkRow(
                    NavItem.SETTINGS.icon(),
                    stringResource(R.string.settings),
                    when {
                        updateAvailable && latestVersion != null -> stringResource(R.string.you_update_available_version, latestVersion)
                        updateAvailable -> stringResource(R.string.you_update_available)
                        else -> stringResource(R.string.more_settings_desc)
                    },
                ) { onOpen(NavItem.SETTINGS) }
                HorizontalDivider(Modifier.padding(start = 64.dp), color = MaterialTheme.colorScheme.outlineVariant)
            }
            LinkRow(Icons.Outlined.Dns, stringResource(R.string.more_account), serverHost ?: user.username, onClick = null)
            HorizontalDivider(Modifier.padding(start = 64.dp), color = MaterialTheme.colorScheme.outlineVariant)
            LinkRow(Icons.AutoMirrored.Outlined.Logout, stringResource(R.string.you_sign_out), null, onClick = onSignOut)
        }

        Text(
            // VERSION_CODE is what changes build-to-build; VERSION_NAME is bumped by hand, so show both.
            if (serverVersion != null) {
                stringResource(R.string.you_app_server_version, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE, serverVersion)
            } else {
                stringResource(R.string.you_app_version, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE)
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 20.dp),
        )
        Text(
            stringResource(R.string.more_modified),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
        TextButton(onClick = { runCatching { uriHandler.openUri(SOURCE_URL) } }) { Text(stringResource(R.string.more_source)) }
        Spacer(Modifier.height(16.dp))
    }
}

private fun NavItem.tileLabel(): Int = when (this) {
    NavItem.STATS -> R.string.more_activity
    NavItem.NOTES -> R.string.more_notebook
    else -> labelRes()
}

@Composable
private fun Tile(icon: ImageVector, label: String, modifier: Modifier, onClick: () -> Unit) {
    OrbitCard(modifier, onClick = onClick, shape = RoundedCornerShape(20.dp)) {
        Row(Modifier.heightIn(min = 64.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null)
            Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 14.dp))
        }
    }
}

@Composable
private fun LinkRow(icon: ImageVector, title: String, detail: String?, onClick: (() -> Unit)?) {
    Row(
        (if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null)
        Column(Modifier.weight(1f).padding(start = 20.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            detail?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
        if (onClick != null) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
