package com.bookorbit.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.bookorbit.R

private val COVER_RATIO = 2f / 3f

/** The rounded panel every screen is built from. A hairline edge instead of a shadow keeps it crisp on e-ink. */
@Composable
fun OrbitCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    shape: Shape = RoundedCornerShape(24.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = shape,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier, content = content)
    }
}

/** A serif italic heading with a rule running to the edge, and an optional action after it. */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, trailing: (@Composable RowScope.() -> Unit)? = null) {
    Row(
        modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.titleLarge,
            fontFamily = FontFamily.Serif,
            fontStyle = FontStyle.Italic,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.semantics { heading() },
        )
        HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))
        trailing?.invoke(this)
    }
}

/** The two-way Read / Listen control. A side the book has no file for is left out. */
@Composable
fun ReadListenBar(onRead: (() -> Unit)?, onListen: (() -> Unit)?, modifier: Modifier = Modifier) {
    if (onRead == null && onListen == null) return
    Surface(
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = CircleShape,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (onRead != null) BarHalf(Icons.Outlined.AutoStories, stringResource(R.string.read), filled = true, onRead)
            if (onListen != null) BarHalf(Icons.Outlined.Headphones, stringResource(R.string.listen), filled = onRead == null, onListen)
        }
    }
}

@Composable
private fun RowScope.BarHalf(icon: ImageVector, label: String, filled: Boolean, onClick: () -> Unit) {
    Column(
        Modifier
            .weight(1f)
            .clip(CircleShape)
            .background(if (filled) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
    }
}

/** One of several, side by side in a pill. */
@Composable
fun Choices(labels: List<String>, selected: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.secondaryContainer).padding(4.dp)) {
        labels.forEachIndexed { i, label ->
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (i == selected) MaterialTheme.colorScheme.surface else Color.Transparent)
                    .selectable(i == selected, role = Role.RadioButton) { onSelect(i) }
                    .heightIn(min = 40.dp)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (i == selected) FontWeight.Bold else FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                )
            }
        }
    }
}

/** A round button on a card-coloured disc, for the top corners of a screen. */
@Composable
fun DiscButton(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, size: Dp = 48.dp) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = CircleShape,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.size(size),
    ) {
        Box(contentAlignment = Alignment.Center) { Icon(icon, contentDescription = label) }
    }
}

/**
 * A cover at its own proportions inside a 2:3 space, so square audiobook art isn't cropped and a row
 * of covers still lines up. A book without one gets a plain cover with its title on it.
 */
@Composable
fun BookCover(
    model: Any?,
    title: String?,
    modifier: Modifier = Modifier,
    corner: Dp = 10.dp,
    alignment: Alignment = Alignment.BottomCenter,
    overlay: (@Composable () -> Unit)? = null,
) {
    var ratio by remember(model) { mutableFloatStateOf(COVER_RATIO) }
    var failed by remember(model) { mutableStateOf(false) }
    val shape = RoundedCornerShape(corner)
    Box(modifier.aspectRatio(COVER_RATIO), contentAlignment = alignment) {
        val fitted = if (ratio >= COVER_RATIO) {
            Modifier.fillMaxWidth().aspectRatio(ratio)
        } else {
            Modifier.fillMaxHeight().aspectRatio(ratio, matchHeightConstraintsFirst = true)
        }
        Box(fitted.clip(shape).background(MaterialTheme.colorScheme.secondaryContainer)) {
            if (model != null && !failed) {
                AsyncImage(
                    model = model,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    onSuccess = {
                        val w = it.result.drawable.intrinsicWidth
                        val h = it.result.drawable.intrinsicHeight
                        if (w > 0 && h > 0) ratio = (w.toFloat() / h).coerceIn(0.45f, 1.4f)
                    },
                    onError = { failed = true },
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Text(
                    title ?: stringResource(R.string.card_unknown),
                    style = MaterialTheme.typography.labelLarge,
                    fontFamily = FontFamily.Serif,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    textAlign = TextAlign.Center,
                    maxLines = 5,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.align(Alignment.Center).padding(8.dp),
                )
            }
            overlay?.invoke()
        }
    }
}
