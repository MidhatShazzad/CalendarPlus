package io.github.midhatshazzad.calendarplus.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.EventNote
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import io.github.midhatshazzad.calendarplus.feature.agenda.AgendaScreen
import io.github.midhatshazzad.calendarplus.feature.agenda.FreeTimeScreen
import io.github.midhatshazzad.calendarplus.feature.calendar.CalendarScreen
import io.github.midhatshazzad.calendarplus.feature.events.EventEditorScreen
import io.github.midhatshazzad.calendarplus.feature.planner.PlannerScreen
import io.github.midhatshazzad.calendarplus.feature.planner.AnnualEventsScreen
import io.github.midhatshazzad.calendarplus.feature.planner.ScheduleBuilderScreen
import io.github.midhatshazzad.calendarplus.feature.search.SearchScreen
import io.github.midhatshazzad.calendarplus.feature.settings.SettingsScreen
import java.time.LocalDate

sealed class TopLevelDestination(
    val route: String,
    val label: String,
    val icon: ImageVector,
) {
    data object Calendar : TopLevelDestination("calendar", "Calendar", Icons.Default.CalendarMonth)
    data object Agenda : TopLevelDestination("agenda", "Agenda", Icons.Default.ViewAgenda)
    data object Planner : TopLevelDestination("planner", "Planner", Icons.AutoMirrored.Filled.EventNote)
    data object Statistics : TopLevelDestination("statistics", "Stats", Icons.Default.BarChart)
    data object Settings : TopLevelDestination("settings", "Settings", Icons.Default.Settings)
}

private val topLevelDestinations = listOf(
    TopLevelDestination.Calendar,
    TopLevelDestination.Agenda,
    TopLevelDestination.Planner,
    TopLevelDestination.Statistics,
    TopLevelDestination.Settings,
)

data class EventDeepLink(
    val eventId: Long,
    val occurrenceStart: String,
)

private const val SEARCH_ROUTE = "search"
private const val ANNUAL_EVENTS_ROUTE = "annual_events"
private const val FREE_TIME_ROUTE = "free_time"
private const val EVENT_EDITOR_ROUTE =
    "event_editor?eventId={eventId}&initialDate={initialDate}&occurrenceStart={occurrenceStart}"
private const val SCHEDULE_BUILDER_ROUTE = "schedule_builder?scheduleId={scheduleId}"

@Composable
fun CalendarPlusNav(
    pendingDeepLink: EventDeepLink? = null,
    onDeepLinkConsumed: () -> Unit = {},
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    var calendarSelectedDateStr by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    val calendarSelectedDate = runCatching { LocalDate.parse(calendarSelectedDateStr) }.getOrElse { LocalDate.now() }

    LaunchedEffect(pendingDeepLink) {
        if (pendingDeepLink != null) {
            val initialDate = pendingDeepLink.occurrenceStart.substringBefore('T')
                .ifBlank { LocalDate.now().toString() }
            navController.navigate(
                "event_editor?eventId=${pendingDeepLink.eventId}&initialDate=$initialDate&occurrenceStart=${pendingDeepLink.occurrenceStart}",
            ) {
                launchSingleTop = true
            }
            onDeepLinkConsumed()
        }
    }
    val isTopLevel = topLevelDestinations.any { dest ->
        currentDestination?.hierarchy?.any { it.route == dest.route } == true
    }
    val currentRoute = currentDestination?.route
    val showFab = currentRoute == TopLevelDestination.Calendar.route ||
        currentRoute == TopLevelDestination.Agenda.route ||
        currentRoute == TopLevelDestination.Planner.route

    Scaffold(
        bottomBar = {
            if (isTopLevel) {
                NavigationBar {
                    topLevelDestinations.forEach { dest ->
                        val selected = currentDestination?.hierarchy?.any { it.route == dest.route } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(dest.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(dest.icon, contentDescription = dest.label) },
                            label = { Text(dest.label) },
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            if (showFab) {
                FloatingActionButton(
                    onClick = {
                        if (currentRoute == TopLevelDestination.Planner.route) {
                            navController.navigate("schedule_builder?scheduleId=-1")
                        } else {
                            val targetDate = if (currentRoute == TopLevelDestination.Calendar.route) {
                                calendarSelectedDate
                            } else {
                                LocalDate.now()
                            }
                            navController.navigate("event_editor?eventId=-1&initialDate=$targetDate&occurrenceStart=")
                        }
                    },
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add")
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = TopLevelDestination.Calendar.route,
            modifier = Modifier.padding(innerPadding),
        ) {
            composable(TopLevelDestination.Calendar.route) {
                CalendarScreen(
                    onEventClick = { eventId, occurrenceStart ->
                        navController.navigate(
                            "event_editor?eventId=$eventId&initialDate=$calendarSelectedDate&occurrenceStart=$occurrenceStart",
                        )
                    },
                    onSearchClick = { navController.navigate(SEARCH_ROUTE) },
                    onSelectedDateChange = { calendarSelectedDateStr = it.toString() },
                )
            }
            composable(TopLevelDestination.Agenda.route) {
                AgendaScreen(
                    onEventClick = { eventId, occurrenceStart ->
                        navController.navigate(
                            "event_editor?eventId=$eventId&initialDate=${LocalDate.now()}&occurrenceStart=$occurrenceStart",
                        )
                    },
                    onSearchClick = { navController.navigate(SEARCH_ROUTE) },
                    onFreeTimeClick = { navController.navigate(FREE_TIME_ROUTE) },
                )
            }
            composable(FREE_TIME_ROUTE) {
                FreeTimeScreen(onBack = { navController.popBackStack() })
            }
            composable(TopLevelDestination.Planner.route) {
                PlannerScreen(
                    onScheduleClick = { scheduleId ->
                        navController.navigate("schedule_builder?scheduleId=$scheduleId")
                    },
                    onAnnualEventsClick = { navController.navigate(ANNUAL_EVENTS_ROUTE) },
                )
            }
            composable(ANNUAL_EVENTS_ROUTE) {
                AnnualEventsScreen(
                    onBack = { navController.popBackStack() },
                    onEventClick = { eventId, occurrenceStart ->
                        navController.navigate(
                            "event_editor?eventId=$eventId&initialDate=${occurrenceStart.substringBefore('T')}&occurrenceStart=$occurrenceStart",
                        )
                    },
                )
            }
            composable(TopLevelDestination.Statistics.route) {
                PlaceholderScreen("Statistics — Coming in M11")
            }
            composable(TopLevelDestination.Settings.route) {
                SettingsScreen()
            }
            composable(SEARCH_ROUTE) {
                SearchScreen(
                    onBack = { navController.popBackStack() },
                    onEventClick = { eventId ->
                        navController.navigate(
                            "event_editor?eventId=$eventId&initialDate=${LocalDate.now()}&occurrenceStart=",
                        )
                    },
                )
            }
            composable(
                route = EVENT_EDITOR_ROUTE,
                arguments = listOf(
                    navArgument("eventId") {
                        type = NavType.LongType
                        defaultValue = -1L
                    },
                    navArgument("initialDate") {
                        type = NavType.StringType
                        defaultValue = LocalDate.now().toString()
                    },
                    navArgument("occurrenceStart") {
                        type = NavType.StringType
                        defaultValue = ""
                    },
                ),
            ) {
                EventEditorScreen(onBack = { navController.popBackStack() })
            }
            composable(
                route = SCHEDULE_BUILDER_ROUTE,
                arguments = listOf(
                    navArgument("scheduleId") {
                        type = NavType.LongType
                        defaultValue = -1L
                    },
                ),
            ) {
                ScheduleBuilderScreen(onBack = { navController.popBackStack() })
            }
        }
    }
}

@Composable
private fun PlaceholderScreen(text: String) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
