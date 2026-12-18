package io.github.midhatshazzad.calendarplus.feature.events

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class EventEditorValidationTest {

    @Test
    fun timedEvent_rejectsEndBeforeOrEqualToStart() {
        val date = LocalDate.of(2026, 12, 18)
        val invalidEqual = EventEditorUiState(
            title = "Meeting",
            isAllDay = false,
            startDate = date,
            endDate = date,
            startTime = LocalTime.of(10, 0),
            endTime = LocalTime.of(10, 0),
        )
        val invalidBefore = invalidEqual.copy(endTime = LocalTime.of(9, 30))
        val valid = invalidEqual.copy(endTime = LocalTime.of(10, 30))

        assertNotNull(EventEditorViewModel.validateEventRange(invalidEqual))
        assertNotNull(EventEditorViewModel.validateEventRange(invalidBefore))
        assertNull(EventEditorViewModel.validateEventRange(valid))
    }

    @Test
    fun allDayEvent_allowsSameDayAndRejectsEndBeforeStart() {
        val date = LocalDate.of(2026, 12, 18)
        val sameDay = EventEditorUiState(
            title = "Holiday",
            isAllDay = true,
            startDate = date,
            endDate = date,
        )
        val invalid = sameDay.copy(endDate = date.minusDays(1))

        assertNull(EventEditorViewModel.validateEventRange(sameDay))
        assertNotNull(EventEditorViewModel.validateEventRange(invalid))
    }
}
