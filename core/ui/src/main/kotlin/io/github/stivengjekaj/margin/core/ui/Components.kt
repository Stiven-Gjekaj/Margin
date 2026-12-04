package io.github.stivengjekaj.margin.core.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.stivengjekaj.margin.core.theme.Margin

/**
 * Gives a painter for an icon. The default uses the built-in vectors of the theme style.
 * An icon pack can give its own painter for some icons.
 */
fun interface IconPainterProvider {
    @Composable
    fun painterFor(icon: AppIcon): Painter?
}

val LocalIconPainterProvider = staticCompositionLocalOf { IconPainterProvider { null } }

@Composable
fun appIconPainter(icon: AppIcon): Painter =
    LocalIconPainterProvider.current.painterFor(icon) ?: rememberVectorPainter(icon.vector(Margin.spec.icons.style))

/** An icon in the theme style. Give [contentDescription] when the icon carries meaning alone. */
@Composable
fun MarginIcon(
    icon: AppIcon,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = Margin.colors.textSecondary,
    size: Dp = 24.dp
) {
    val painter = appIconPainter(icon)
    // An icon-pack bitmap keeps its own colors.
    val packIcon = LocalIconPainterProvider.current.painterFor(icon) != null
    Icon(
        painter = painter,
        contentDescription = contentDescription,
        modifier = modifier.size(size),
        tint = if (packIcon) Color.Unspecified else tint
    )
}

/** An icon button with a 48 dp touch target and a label for TalkBack. */
@Composable
fun MarginIconButton(
    icon: AppIcon,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = Margin.colors.textSecondary
) {
    IconButton(onClick = onClick, modifier = modifier, enabled = enabled) {
        MarginIcon(icon, contentDescription, tint = if (enabled) tint else Margin.colors.textTertiary)
    }
}

/** A card that follows the shape, border and elevation of the theme. */
@Composable
fun MarginCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentPadding: Dp = Margin.spacing.lg,
    content: @Composable ColumnScope.() -> Unit
) {
    val shapes = Margin.shapes
    val colors = Margin.colors
    val border = if (shapes.cardBorder) BorderStroke(1.dp, colors.border) else null
    val cardColors = CardDefaults.cardColors(containerColor = colors.surface, contentColor = colors.textPrimary)
    val elevation = CardDefaults.cardElevation(defaultElevation = shapes.cardElevation)
    if (onClick != null) {
        Card(onClick = onClick, modifier = modifier, shape = shapes.medium, colors = cardColors, elevation = elevation, border = border) {
            Column(Modifier.padding(contentPadding), content = content)
        }
    } else {
        Card(modifier = modifier, shape = shapes.medium, colors = cardColors, elevation = elevation, border = border) {
            Column(Modifier.padding(contentPadding), content = content)
        }
    }
}

/** The top bar of a screen. It is transparent, so the theme background shows. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarginTopBar(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    backDescription: String = "Back",
    actions: @Composable RowScope.() -> Unit = {}
) {
    TopAppBar(
        modifier = modifier,
        title = {
            Text(
                title,
                style = Margin.type.title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() }
            )
        },
        navigationIcon = {
            if (onBack != null) MarginIconButton(AppIcon.Back, backDescription, onBack, tint = Margin.colors.textPrimary)
        },
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Transparent,
            scrolledContainerColor = Margin.colors.surface,
            titleContentColor = Margin.colors.textPrimary,
            actionIconContentColor = Margin.colors.textSecondary,
            navigationIconContentColor = Margin.colors.textPrimary
        )
    )
}

/** A centered message for a screen that has no content yet. */
@Composable
fun EmptyState(
    icon: AppIcon,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null
) {
    Box(modifier.fillMaxSize().padding(Margin.spacing.xl), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Margin.spacing.md)) {
            MarginIcon(icon, null, size = 56.dp, tint = Margin.colors.textTertiary)
            Text(title, style = Margin.type.title, color = Margin.colors.textPrimary, textAlign = TextAlign.Center)
            Text(message, style = Margin.type.body, color = Margin.colors.textSecondary, textAlign = TextAlign.Center)
            action?.invoke()
        }
    }
}

/** A small heading above a group of items. */
@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier, trailing: (@Composable () -> Unit)? = null) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = Margin.spacing.lg, vertical = Margin.spacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text,
            style = Margin.type.label,
            color = Margin.colors.primary,
            modifier = Modifier.weight(1f).semantics { heading() }
        )
        trailing?.invoke()
    }
}

/** One row in a list. It has a 56 dp minimum height. */
@Composable
fun MarginListItem(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null
) {
    val click = if (onClick != null) Modifier.clickable(onClickLabel = onClickLabel, role = Role.Button, onClick = onClick) else Modifier
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .then(click)
            .padding(horizontal = Margin.spacing.lg, vertical = Margin.spacing.listItemVertical),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Margin.spacing.md)
    ) {
        leading?.invoke()
        Column(Modifier.weight(1f)) {
            Text(title, style = Margin.type.body, color = Margin.colors.textPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = Margin.type.caption,
                    color = Margin.colors.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        trailing?.invoke()
    }
}

/** A dot whose fill shows a confidence from 0 to 1. */
@Composable
fun ConfidenceDot(confidence: Float, modifier: Modifier = Modifier) {
    val c = Margin.colors
    val color = when {
        confidence >= 0.75f -> c.primary
        confidence >= 0.5f -> c.secondary
        else -> c.textTertiary
    }
    Box(modifier.size(8.dp).clip(CircleShape).then(Modifier.semantics { }).padding(0.dp)) {
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) { drawCircle(color) }
    }
}
