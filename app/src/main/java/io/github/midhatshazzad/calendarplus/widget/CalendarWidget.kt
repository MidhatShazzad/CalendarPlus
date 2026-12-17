package io.github.midhatshazzad.calendarplus.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalSize
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.cornerRadius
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
import androidx.glance.unit.ColorProvider
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import io.github.midhatshazzad.calendarplus.MainActivity
import io.github.midhatshazzad.calendarplus.data.repo.CalendarRepository
import io.github.midhatshazzad.calendarplus.domain.model.Occurrence
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

data class WidgetAgendaItem(
    val title: String,
    val subtitle: String,
    val location: String,
    val accentColor: Color?,
)

data class CalendarWidgetData(
    val today: LocalDate,
    val todayRemainingCount: Int,
    val todayItems: List<WidgetAgendaItem>,
    val weeklyItems: List<WidgetAgendaItem>,
    val detailedItems: List<WidgetAgendaItem>,
)

/**
 * Resolves the widget surface background. Extracted so future updates can swap in
 * weather-driven translucent backgrounds without changing widget layouts.
 */
private object WidgetSurfaceStyle {
    val translucentGrey = Color(0xCC2B2D30)
    val cardOverlay = Color(0x33FFFFFF)
    val primaryText = Color(0xFFF5F5F7)
    val secondaryText = Color(0xFFB8BDC4)
    val defaultAccent = Color(0xFF7AB8FF)
}

open class CalendarWidget : GlanceAppWidget() {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface WidgetEntryPoint {
        fun repository(): CalendarRepository
    }

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(SIZE_5X1, SIZE_5X2),
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val entryPoint = EntryPointAccessors.fromApplication(context, WidgetEntryPoint::class.java)
        val repository = entryPoint.repository()

        val today = LocalDate.now()
        val now = ZonedDateTime.now()
        val categories = repository.observeCategories().first().associateBy { it.id }
        val occurrences = repository.getOccurrencesOnce(today, today.plusDays(6))

        val remainingUpcoming = occurrences.filter { occ ->
            val occDate = occ.startDate ?: occ.startZoned?.toLocalDate() ?: today
            if (occDate.isAfter(today)) {
                true
            } else {
                occ.isAllDay || occ.endZoned?.isAfter(now) == true
            }
        }

        fun Occurrence.toWidgetItem(includeDate: Boolean): WidgetAgendaItem {
            val occDate = startDate ?: startZoned?.toLocalDate() ?: today
            val timePart = if (isAllDay) {
                "All day"
            } else {
                val start = startZoned?.format(timeFormatter).orEmpty()
                val end = endZoned?.format(timeFormatter).orEmpty()
                if (end.isNotEmpty()) "$start–$end" else start
            }
            val datePart = when {
                !includeDate -> ""
                occDate == today -> "Today · "
                occDate == today.plusDays(1) -> "Tomorrow · "
                else -> "${occDate.format(shortDateFormatter)} · "
            }
            val colorLong = colorArgb ?: categoryId?.let { categories[it]?.colorArgb }
            return WidgetAgendaItem(
                title = title,
                subtitle = "$datePart$timePart",
                location = location,
                accentColor = colorLong?.let { Color(it) },
            )
        }

        val todayOccs = remainingUpcoming.filter { occ ->
            val occDate = occ.startDate ?: occ.startZoned?.toLocalDate() ?: today
            occDate == today
        }

        val data = CalendarWidgetData(
            today = today,
            todayRemainingCount = todayOccs.size,
            todayItems = todayOccs.take(2).map { it.toWidgetItem(includeDate = false) },
            weeklyItems = remainingUpcoming
                .filter { occ -> (occ.startDate ?: occ.startZoned?.toLocalDate() ?: today).isAfter(today) }
                .take(3)
                .map { it.toWidgetItem(includeDate = true) },
            detailedItems = remainingUpcoming.take(4).map { it.toWidgetItem(includeDate = true) },
        )

        provideContent {
            GlanceTheme {
                val size = LocalSize.current
                if (size.height < 100.dp) {
                    Widget5x1(data)
                } else {
                    Widget5x2(data)
                }
            }
        }
    }

    companion object {
        // 5 tiles horizontal x 1 tile vertical, and 5 tiles horizontal x 2 tiles vertical
        private val SIZE_5X1 = DpSize(250.dp, 40.dp)
        private val SIZE_5X2 = DpSize(250.dp, 100.dp)

        private val shortDateFormatter = DateTimeFormatter.ofPattern("MMM d")
        private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    }
}

/**
 * 5x1 widget:
 * - Leftmost 1 tile: Day number on top of Month abbreviation
 * - Next 2 tiles: Today's event #1
 * - Rightmost 2 tiles: Today's event #2 (or remaining indicator / empty message)
 */
@Composable
private fun Widget5x1(data: CalendarWidgetData) {
    val contentWidth = (LocalSize.current.width - 16.dp).coerceAtLeast(200.dp)
    val dateTileWidth = contentWidth * 0.2f

    Row(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(WidgetSurfaceStyle.translucentGrey)
            .cornerRadius(16.dp)
            .clickable(actionStartActivity<MainActivity>())
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Tile 1 (1/5 width): Day number over Month
        Column(
            modifier = GlanceModifier
                .width(dateTileWidth)
                .fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = data.today.dayOfMonth.toString(),
                style = TextStyle(
                    color = ColorProvider(WidgetSurfaceStyle.primaryText),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
            Text(
                text = data.today.format(DateTimeFormatter.ofPattern("MMM")).uppercase(),
                style = TextStyle(
                    color = ColorProvider(WidgetSurfaceStyle.defaultAccent),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
        }

        if (data.todayItems.isEmpty()) {
            // Tiles 2..5: Clear schedule message
            Box(
                modifier = GlanceModifier
                    .defaultWeight()
                    .fillMaxHeight()
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    text = "No events remaining today",
                    maxLines = 1,
                    style = TextStyle(
                        color = ColorProvider(WidgetSurfaceStyle.secondaryText),
                        fontSize = 12.sp,
                    ),
                )
            }
        } else {
            // Tiles 2..3: First event (2 tiles wide)
            Box(
                modifier = GlanceModifier
                    .defaultWeight()
                    .fillMaxHeight()
                    .padding(horizontal = 4.dp),
            ) {
                CompactEventSlot(item = data.todayItems[0])
            }

            // Tiles 4..5: Second event (2 tiles wide) or clear indicator
            Box(
                modifier = GlanceModifier
                    .defaultWeight()
                    .fillMaxHeight()
                    .padding(start = 4.dp),
            ) {
                if (data.todayItems.size >= 2) {
                    CompactEventSlot(item = data.todayItems[1])
                } else {
                    Box(
                        modifier = GlanceModifier
                            .fillMaxSize()
                            .background(WidgetSurfaceStyle.cardOverlay)
                            .cornerRadius(10.dp)
                            .padding(horizontal = 8.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Text(
                            text = "Clear after",
                            maxLines = 1,
                            style = TextStyle(
                                color = ColorProvider(WidgetSurfaceStyle.secondaryText),
                                fontSize = 11.sp,
                            ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactEventSlot(item: WidgetAgendaItem) {
    val barColor = item.accentColor ?: WidgetSurfaceStyle.defaultAccent
    Row(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(WidgetSurfaceStyle.cardOverlay)
            .cornerRadius(10.dp)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = GlanceModifier
                .width(3.dp)
                .fillMaxHeight()
                .cornerRadius(2.dp)
                .background(barColor),
        ) {}
        Spacer(modifier = GlanceModifier.width(6.dp))
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                text = item.title,
                maxLines = 1,
                style = TextStyle(
                    color = ColorProvider(WidgetSurfaceStyle.primaryText),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                ),
            )
            Text(
                text = item.subtitle,
                maxLines = 1,
                style = TextStyle(
                    color = ColorProvider(WidgetSurfaceStyle.secondaryText),
                    fontSize = 10.sp,
                ),
            )
        }
    }
}

/**
 * 5x2 widget: today's agenda in the first row and the upcoming week in the second.
 */
@Composable
private fun Widget5x2(data: CalendarWidgetData) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(WidgetSurfaceStyle.translucentGrey)
            .cornerRadius(16.dp)
            .clickable(actionStartActivity<MainActivity>())
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = GlanceModifier.defaultWeight().fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "TODAY",
                style = TextStyle(
                    color = ColorProvider(WidgetSurfaceStyle.defaultAccent),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
            Text(
                text = data.todayItems.take(2).joinToString("   ·   ") { "${it.subtitle} ${it.title}" }
                    .ifBlank { "No more events today" },
                maxLines = 2,
                style = TextStyle(
                    color = ColorProvider(WidgetSurfaceStyle.primaryText),
                    fontSize = 11.sp,
                ),
            )
        }
        Box(
            modifier = GlanceModifier.fillMaxWidth().height(1.dp).background(WidgetSurfaceStyle.cardOverlay),
        ) {}
        Row(
            modifier = GlanceModifier.defaultWeight().fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "WEEK",
                modifier = GlanceModifier.width(42.dp),
                style = TextStyle(
                    color = ColorProvider(WidgetSurfaceStyle.defaultAccent),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
            if (data.weeklyItems.isEmpty()) {
                Text(
                    text = "No more events this week",
                    style = TextStyle(
                        color = ColorProvider(WidgetSurfaceStyle.secondaryText),
                        fontSize = 11.sp,
                    ),
                )
            } else {
                data.weeklyItems.forEach { item ->
                    Column(
                        modifier = GlanceModifier.defaultWeight().padding(horizontal = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = item.subtitle.substringBefore(" · ").uppercase(),
                            maxLines = 1,
                            style = TextStyle(
                                color = ColorProvider(WidgetSurfaceStyle.secondaryText),
                                fontSize = 8.sp,
                            ),
                        )
                        Text(
                            text = item.title,
                            maxLines = 1,
                            style = TextStyle(
                                color = ColorProvider(WidgetSurfaceStyle.primaryText),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailedEventRow(item: WidgetAgendaItem) {
    val barColor = item.accentColor ?: WidgetSurfaceStyle.defaultAccent
    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .background(WidgetSurfaceStyle.cardOverlay)
            .cornerRadius(8.dp)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = GlanceModifier
                .width(3.dp)
                .height(22.dp)
                .cornerRadius(2.dp)
                .background(barColor),
        ) {}
        Spacer(modifier = GlanceModifier.width(8.dp))
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                text = item.title,
                maxLines = 1,
                style = TextStyle(
                    color = ColorProvider(WidgetSurfaceStyle.primaryText),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                ),
            )
            val detail = if (item.location.isNotBlank()) "${item.subtitle} · ${item.location}" else item.subtitle
            Text(
                text = detail,
                maxLines = 1,
                style = TextStyle(
                    color = ColorProvider(WidgetSurfaceStyle.secondaryText),
                    fontSize = 10.sp,
                ),
            )
        }
    }
}
