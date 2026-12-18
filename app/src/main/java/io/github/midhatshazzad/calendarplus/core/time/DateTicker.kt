package io.github.midhatshazzad.calendarplus.core.time

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Emits the current [LocalDate] immediately and re-emits shortly after midnight so
 * long-lived ViewModels never freeze on a stale date.
 */
@Singleton
class DateTicker @Inject constructor() {
    val currentDate: Flow<LocalDate> = flow {
        while (true) {
            val today = LocalDate.now()
            emit(today)
            val zone = ZoneId.systemDefault()
            val nextMidnightMillis = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val delayMillis = (nextMidnightMillis - System.currentTimeMillis() + 100L)
                .coerceIn(1_000L, 86_400_100L)
            delay(delayMillis)
        }
    }.distinctUntilChanged()
}
