package io.github.stivengjekaj.margin.feature.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import io.github.stivengjekaj.margin.core.theme.FontResolver
import io.github.stivengjekaj.margin.core.theme.Margin
import io.github.stivengjekaj.margin.core.theme.MarginTheme
import io.github.stivengjekaj.margin.core.theme.ThemeSpec
import io.github.stivengjekaj.margin.core.ui.AppIcon
import io.github.stivengjekaj.margin.core.ui.BackgroundLayer
import io.github.stivengjekaj.margin.core.ui.LocalBackgroundDir
import io.github.stivengjekaj.margin.core.ui.MarginCard
import io.github.stivengjekaj.margin.core.ui.MarginIcon
import java.io.File

/** A small live view of the notes list, the editor and the calendar in [spec]. */
@Composable
internal fun ThemePreview(spec: ThemeSpec, fonts: FontResolver, backgroundDir: File, modifier: Modifier = Modifier) {
    MarginTheme(spec, fonts) {
        CompositionLocalProvider(LocalBackgroundDir provides backgroundDir) {
            Row(
                modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .clip(Margin.shapes.large)
                    .border(1.dp, Margin.colors.border, Margin.shapes.large)
                    .clearAndSetSemantics { }
            ) {
                Box(Modifier.weight(1f).fillMaxSize()) {
                    BackgroundLayer(spec.backgrounds.notes)
                    Column(Modifier.padding(Margin.spacing.sm), verticalArrangement = Arrangement.spacedBy(Margin.spacing.xs)) {
                        Text("Notes", style = Margin.type.title, color = Margin.colors.textPrimary)
                        listOf("Plans", "Reading list", "Daily").forEach { t ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                MarginIcon(AppIcon.Note, null, size = 16.dp, tint = Margin.colors.textTertiary)
                                Spacer(Modifier.width(6.dp))
                                Text(t, style = Margin.type.bodySmall, color = Margin.colors.textPrimary)
                            }
                        }
                        MarginCard(contentPadding = Margin.spacing.sm) {
                            Text("# Plans", style = Margin.type.heading3.copy(fontSize = Margin.type.body.fontSize), color = Margin.colors.textPrimary)
                            val c = Margin.colors
                            Text(
                                buildAnnotatedString {
                                    append("Call the dentist ")
                                    withStyle(SpanStyle(color = c.mentionHighlight, textDecoration = TextDecoration.Underline)) { append("next Friday") }
                                    append(" ")
                                    withStyle(SpanStyle(color = c.accent)) { append("#health") }
                                },
                                style = Margin.type.editor.copy(fontSize = Margin.type.bodySmall.fontSize, lineHeight = Margin.type.bodySmall.lineHeight),
                                color = c.textPrimary
                            )
                            Text("`code`", style = Margin.type.mono.copy(fontSize = Margin.type.caption.fontSize), color = c.textSecondary)
                        }
                    }
                }
                Box(Modifier.weight(1f).fillMaxSize()) {
                    BackgroundLayer(spec.backgrounds.calendar)
                    Column(Modifier.padding(Margin.spacing.sm)) {
                        Text("March", style = Margin.type.title, color = Margin.colors.textPrimary)
                        val levels = listOf(-1, 0, 2, -1, 1, 4, -1, 3, -1, 0, -1, 2, 1, -1, -1, 3, 0, -1, 4, -1, 1)
                        for (w in 0 until 3) {
                            Row {
                                for (d in 0 until 7) {
                                    val l = levels[w * 7 + d]
                                    Box(
                                        Modifier
                                            .weight(1f)
                                            .aspectRatio(1f)
                                            .padding(1.dp)
                                            .clip(Margin.shapes.small)
                                            .background(if (l >= 0) Margin.colors.density(l) else Margin.colors.surface),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            "${w * 7 + d + 1}",
                                            style = Margin.type.caption.copy(fontSize = Margin.type.caption.fontSize * 0.8f),
                                            color = Margin.colors.textPrimary
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Box(Modifier.fillMaxWidth().clip(Margin.shapes.small).background(Margin.colors.primary).padding(horizontal = 6.dp, vertical = 3.dp)) {
                            Text("15:00 Dentist", style = Margin.type.caption, color = Margin.colors.onPrimary, fontWeight = FontWeight.Medium)
                        }
                        Spacer(Modifier.height(4.dp))
                        Box(
                            Modifier.size(width = 64.dp, height = 22.dp).clip(Margin.shapes.pill).background(Margin.colors.accent),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Today", style = Margin.type.caption, color = Margin.colors.onAccent)
                        }
                    }
                }
            }
        }
    }
}

/** A small card for the theme gallery: the main colors and the name. */
@Composable
internal fun ThemeTile(spec: ThemeSpec, fonts: FontResolver, active: Boolean, modifier: Modifier = Modifier) {
    MarginTheme(spec, fonts) {
        Column(
            modifier
                .clip(Margin.shapes.medium)
                .background(Margin.colors.background)
                .border(if (active) BorderStroke(3.dp, Margin.colors.primary) else BorderStroke(1.dp, Margin.colors.border), Margin.shapes.medium)
                .padding(Margin.spacing.sm)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(Margin.colors.primary, Margin.colors.accent, Margin.colors.surfaceHigh, Margin.colors.textPrimary).forEach {
                    Box(Modifier.size(18.dp).clip(Margin.shapes.pill).background(it))
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(spec.name, style = Margin.type.label, color = Margin.colors.textPrimary, maxLines = 1)
            Text("Aa", style = Margin.type.editor, color = Margin.colors.textSecondary)
        }
    }
}
