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

private val monthAbbrevFormatter = DateTimeFormatter.ofPattern("MMM")

data class WidgetAgendaItem(
    val title: String,
    val subtitle: String,
    val accentColor: Color?,
)

data class CalendarWidgetData(
    val today: LocalDate,
    val todayItems: List<WidgetAgendaItem>,
    val weeklyItems: List<WidgetAgendaItem>,
)

open class CalendarWidget : GlanceAppWidget() {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface WidgetEntryPoint {
        fun repository(): CalendarRepository
    }

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(SIZE_5X1, SIZE_5X2),
    )

    protected open fun isCompactLayout(size: DpSize): Boolean = size.height < 100.dp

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
                accentColor = colorLong?.let { Color(it) },
            )
        }

        val todayOccs = remainingUpcoming.filter { occ ->
            val occDate = occ.startDate ?: occ.startZoned?.toLocalDate() ?: today
            occDate == today
        }

        val data = CalendarWidgetData(
            today = today,
            todayItems = todayOccs.take(2).map { it.toWidgetItem(includeDate = false) },
            weeklyItems = remainingUpcoming
                .filter { occ -> (occ.startDate ?: occ.startZoned?.toLocalDate() ?: today).isAfter(today) }
                .take(3)
                .map { it.toWidgetItem(includeDate = true) },
        )

        provideContent {
            GlanceTheme {
                val size = LocalSize.current
                if (isCompactLayout(size)) {
                    Widget5x1(data)
                } else {
                    Widget5x2(data)
                }
            }
        }
    }

    companion object {
        private val SIZE_5X1 = DpSize(250.dp, 40.dp)
        private val SIZE_5X2 = DpSize(250.dp, 100.dp)

        private val shortDateFormatter = DateTimeFormatter.ofPattern("MMM d")
        private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    }
}

@Composable
private fun Widget5x1(data: CalendarWidgetData) {
    val contentWidth = (LocalSize.current.width - 16.dp).coerceAtLeast(200.dp)
    val dateTileWidth = contentWidth * 0.2f

    Row(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(GlanceTheme.colors.surface)
            .cornerRadius(16.dp)
            .clickable(actionStartActivity<MainActivity>())
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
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
                    color = GlanceTheme.colors.onSurface,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
            Text(
                text = data.today.format(monthAbbrevFormatter).uppercase(),
                style = TextStyle(
                    color = GlanceTheme.colors.primary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
        }

        if (data.todayItems.isEmpty()) {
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
                        color = GlanceTheme.colors.onSurfaceVariant,
                        fontSize = 12.sp,
                    ),
                )
            }
        } else {
            Box(
                modifier = GlanceModifier
                    .defaultWeight()
                    .fillMaxHeight()
                    .padding(horizontal = 4.dp),
            ) {
                CompactEventSlot(item = data.todayItems[0])
            }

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
                            .background(GlanceTheme.colors.secondaryContainer)
                            .cornerRadius(10.dp)
                            .padding(horizontal = 8.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Text(
                            text = "Clear after",
                            maxLines = 1,
                            style = TextStyle(
                                color = GlanceTheme.colors.onSurfaceVariant,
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
    val barColorProvider = item.accentColor?.let { ColorProvider(it) } ?: GlanceTheme.colors.primary
    Row(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(GlanceTheme.colors.secondaryContainer)
            .cornerRadius(10.dp)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = GlanceModifier
                .width(3.dp)
                .fillMaxHeight()
                .cornerRadius(2.dp)
                .background(barColorProvider),
        ) {}
        Spacer(modifier = GlanceModifier.width(6.dp))
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                text = item.title,
                maxLines = 1,
                style = TextStyle(
                    color = GlanceTheme.colors.onSurface,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                ),
            )
            Text(
                text = item.subtitle,
                maxLines = 1,
                style = TextStyle(
                    color = GlanceTheme.colors.onSurfaceVariant,
                    fontSize = 10.sp,
                ),
            )
        }
    }
}

@Composable
private fun Widget5x2(data: CalendarWidgetData) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(GlanceTheme.colors.surface)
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
                    color = GlanceTheme.colors.primary,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
            Text(
                text = data.todayItems.take(2).joinToString("   ·   ") { "${it.subtitle} ${it.title}" }
                    .ifBlank { "No more events today" },
                maxLines = 2,
                style = TextStyle(
                    color = GlanceTheme.colors.onSurface,
                    fontSize = 11.sp,
                ),
            )
        }
        Box(
            modifier = GlanceModifier.fillMaxWidth().height(1.dp).background(GlanceTheme.colors.outline),
        ) {}
        Row(
            modifier = GlanceModifier.defaultWeight().fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "WEEK",
                modifier = GlanceModifier.width(42.dp),
                style = TextStyle(
                    color = GlanceTheme.colors.primary,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
            if (data.weeklyItems.isEmpty()) {
                Text(
                    text = "No more events this week",
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurfaceVariant,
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
                                color = GlanceTheme.colors.onSurfaceVariant,
                                fontSize = 8.sp,
                            ),
                        )
                        Text(
                            text = item.title,
                            maxLines = 1,
                            style = TextStyle(
                                color = GlanceTheme.colors.onSurface,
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
