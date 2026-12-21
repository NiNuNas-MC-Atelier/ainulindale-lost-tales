package com.ninuna.losttales.client.mapmarker;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public final class LostTalesLotrMapCalendarTest {
    @Test
    public void theClockStartsAtDawn() {
        assertEquals("06:00",
                LostTalesLotrMapCalendar.formatTime(0L));
        assertEquals("12:00",
                LostTalesLotrMapCalendar.formatTime(6000L));
        assertEquals("18:00",
                LostTalesLotrMapCalendar.formatTime(12000L));
        assertEquals("00:00",
                LostTalesLotrMapCalendar.formatTime(18000L));
    }

    @Test
    public void theClockIsAlwaysFourDigitsAndWrapsWithTheDay() {
        assertEquals("06:30",
                LostTalesLotrMapCalendar.formatTime(500L));
        assertEquals("07:03",
                LostTalesLotrMapCalendar.formatTime(1050L));
        assertEquals("06:00",
                LostTalesLotrMapCalendar.formatTime(24000L * 91L));
        assertEquals("05:00",
                LostTalesLotrMapCalendar.formatTime(-1000L));
    }
}
