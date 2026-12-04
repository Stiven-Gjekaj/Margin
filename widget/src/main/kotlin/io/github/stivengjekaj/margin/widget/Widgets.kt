package io.github.stivengjekaj.margin.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import io.github.stivengjekaj.margin.core.data.mentions.CalendarEntry
import io.github.stivengjekaj.margin.core.model.NoteMeta
import io.github.stivengjekaj.margin.core.theme.MarginColors
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlinx.coroutines.flow.first

private fun dayStartMs(d: LocalDate) = d.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

private fun localDate(ms: Long) = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate()

// ---------------- Agenda ----------------

class AgendaWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val deps = context.widgetDeps()
        val settings = deps.settings().current()
        val colors = context.widgetColors(settings)
        val today = LocalDate.now()
        val entries = deps.mentions().range(dayStartMs(today), dayStartMs(today.plusDays(settings.widgetDays.toLong()))).first()
        val use24 = settings.layout.use24Hour
        provideContent { WidgetTheme(colors) { AgendaContent(context, entries, use24, colors.text) } }
    }
}

@Composable
private fun AgendaContent(context: Context, entries: List<CalendarEntry>, use24: Boolean, tx: WidgetText) {
    val c = GlanceTheme.colors
    val groups = entries.groupBy { localDate(it.mention.effectiveStart) }
    Column(GlanceModifier.fillMaxSize().background(c.background).cornerRadius(20.dp).padding(12.dp)) {
        Row(GlanceModifier.fillMaxWidth().clickable(actionStartActivity(context.openAppIntent())), verticalAlignment = Alignment.CenterVertically) {
            Text(context.getString(R.string.w_today), style = TextStyle(color = c.primary, fontWeight = FontWeight.Bold, fontSize = tx.title))
            Spacer(GlanceModifier.defaultWeight())
            Text(
                "+",
                style = TextStyle(color = c.primary, fontSize = tx.big),
                modifier = GlanceModifier.clickable(actionStartActivity(Intent(context, CaptureActivity::class.java)))
            )
        }
        if (entries.isEmpty()) {
            Text(
                context.getString(R.string.w_nothing),
                style = TextStyle(color = c.onSurfaceVariant, fontSize = tx.small),
                modifier = GlanceModifier.padding(top = 8.dp)
            )
        } else {
            LazyColumn {
                groups.forEach { (day, list) ->
                    item {
                        Text(
                            day.format(DateTimeFormatter.ofPattern("EEE d MMM", androidx.glance.LocalContext.current.resources.configuration.locales[0])),
                            style = TextStyle(color = c.onSurfaceVariant, fontSize = tx.caption, fontWeight = FontWeight.Medium),
                            modifier = GlanceModifier.padding(top = 6.dp)
                        )
                    }
                    items(list, itemId = { it.mention.id }) { e ->
                        val m = e.mention
                        val time = if (m.hasTime) {
                            DateTimeFormatter.ofPattern(
                                if (use24) "HH:mm" else "h:mm a",
                                androidx.glance.LocalContext.current.resources.configuration.locales[0]
                            ).format(Instant.ofEpochMilli(m.effectiveStart).atZone(ZoneId.systemDefault()))
                        } else {
                            context.getString(R.string.w_all_day)
                        }
                        Row(
                            GlanceModifier.fillMaxWidth().padding(
                                vertical = 3.dp
                            ).clickable(actionStartActivity(context.openAppIntent(m.notePath, m.spanStart))),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(GlanceModifier.width(3.dp).height(18.dp).background(c.primary).cornerRadius(2.dp)) {}
                            Text(
                                time,
                                style = TextStyle(color = c.onSurfaceVariant, fontSize = tx.caption),
                                modifier = GlanceModifier.width(64.dp).padding(start = 6.dp)
                            )
                            Text(e.title, style = TextStyle(color = c.onSurface, fontSize = tx.body), maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

class AgendaWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = AgendaWidget()
}

// ---------------- Month ----------------

class MonthWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val deps = context.widgetDeps()
        val settings = deps.settings().current()
        val colors = context.widgetColors(settings)
        val ym = YearMonth.now()
        val entries = deps.mentions().range(dayStartMs(ym.atDay(1)), dayStartMs(ym.atEndOfMonth().plusDays(1))).first()
        val counts = entries.groupingBy { localDate(it.mention.effectiveStart) }.eachCount()
        val monday = settings.layout.weekStartsOnMonday
        provideContent { WidgetTheme(colors) { MonthContent(context, ym, counts, monday, colors) } }
    }
}

@Composable
private fun MonthContent(context: Context, ym: YearMonth, counts: Map<LocalDate, Int>, mondayFirst: Boolean, colors: WidgetColors) {
    val tx = colors.text
    val c = GlanceTheme.colors
    val start = ym.atDay(1).with(TemporalAdjusters.previousOrSame(if (mondayFirst) DayOfWeek.MONDAY else DayOfWeek.SUNDAY))
    val today = LocalDate.now()
    val ramp: MarginColors = colors.light
    Column(GlanceModifier.fillMaxSize().background(c.background).cornerRadius(20.dp).padding(10.dp).clickable(actionStartActivity(context.openAppIntent()))) {
        Text(
            ym.format(DateTimeFormatter.ofPattern("LLLL yyyy", androidx.glance.LocalContext.current.resources.configuration.locales[0])).replaceFirstChar {
                it.uppercase()
            },
            style = TextStyle(color = c.primary, fontWeight = FontWeight.Bold, fontSize = tx.body)
        )
        for (w in 0 until 6) {
            val ws = start.plusDays((w * 7).toLong())
            if (w > 0 && YearMonth.from(ws) != ym) break
            Row(GlanceModifier.fillMaxWidth().defaultWeight()) {
                for (d in 0 until 7) {
                    val date = ws.plusDays(d.toLong())
                    val n = counts[date] ?: 0
                    val level = when {
                        n <= 0 -> -1
                        n == 1 -> 0
                        n == 2 -> 1
                        n <= 4 -> 2
                        else -> 4
                    }
                    val bg = if (level >= 0) androidx.glance.unit.ColorProvider(ramp.density(level)) else c.surfaceVariant
                    // A cell takes an equal share of the row. fillMaxSize here would take the whole row.
                    Box(GlanceModifier.defaultWeight().fillMaxHeight().padding(1.dp), contentAlignment = Alignment.Center) {
                        Box(GlanceModifier.fillMaxSize().background(bg).cornerRadius(6.dp), contentAlignment = Alignment.Center) {
                            Text(
                                "${date.dayOfMonth}",
                                style = TextStyle(
                                    color = if (date == today) {
                                        c.tertiary
                                    } else if (YearMonth.from(date) == ym) {
                                        c.onSurface
                                    } else {
                                        c.outline
                                    },
                                    fontSize = tx.tiny,
                                    fontWeight = if (date == today) FontWeight.Bold else FontWeight.Normal
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

class MonthWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MonthWidget()
}

// ---------------- Quick capture ----------------

class CaptureWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val colors = context.widgetColors(context.widgetDeps().settings().current())
        val tx = colors.text
        provideContent {
            WidgetTheme(colors) {
                val c = GlanceTheme.colors
                Row(
                    GlanceModifier.fillMaxSize().background(c.primary).cornerRadius(28.dp).padding(horizontal = 16.dp)
                        .clickable(actionStartActivity(Intent(context, CaptureActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("+  " + context.getString(R.string.w_add), style = TextStyle(color = c.onPrimary, fontSize = tx.title, fontWeight = FontWeight.Medium))
                }
            }
        }
    }
}

class CaptureWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CaptureWidget()
}

// ---------------- Pinned note ----------------

class PinnedWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val deps = context.widgetDeps()
        val colors = context.widgetColors(deps.settings().current())
        val note: NoteMeta? = deps.notes().pinned.first().firstOrNull()
        val preview = note?.let { n ->
            runCatching { deps.notes().read(n.path).text }.getOrNull()
                ?.lines()?.filter { it.isNotBlank() && !it.startsWith("---") && !it.startsWith("#") }?.take(6)?.joinToString("\n")
        }
        val tx = colors.text
        provideContent {
            WidgetTheme(colors) {
                val c = GlanceTheme.colors
                Column(
                    GlanceModifier.fillMaxSize().background(c.background).cornerRadius(20.dp).padding(12.dp)
                        .clickable(actionStartActivity(context.openAppIntent(note?.path)))
                ) {
                    Text(
                        note?.title ?: context.getString(R.string.w_no_pinned),
                        style = TextStyle(color = c.primary, fontWeight = FontWeight.Bold, fontSize = tx.title),
                        maxLines = 1
                    )
                    if (preview != null) Text(preview, style = TextStyle(color = c.onSurface, fontSize = tx.small), maxLines = 6)
                }
            }
        }
    }
}

class PinnedWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = PinnedWidget()
}
