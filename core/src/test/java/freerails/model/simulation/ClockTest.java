/*
 * FreeRails
 * Copyright (C) 2000-2026 The FreeRails Team
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

/*
 *
 */
package freerails.model.simulation;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Test for Clock.
 */
public class ClockTest {

    /**
     * Tests get year behavior.
     */
    @Test
    public void testGetYear() {
        Clock clock = new Clock(1900, 10, Time.ZERO);
        assertEquals(1900, clock.getYear(new Time(0)));
        assertEquals(1900, clock.getYear(new Time(5)));
        assertEquals(1901, clock.getYear(new Time(10)));
        assertEquals(1950, clock.getYear(new Time(505)));
    }

    /**
     * Tests get year and month behavior.
     */
    @Test
    public void testGetYearAndMonth() {
        Clock clock = new Clock(1900, 12, Time.ZERO);
        assertDate(clock, 0, 1900, 0);
        assertDate(clock, 1, 1900, 1);
        assertDate(clock, 2, 1900, 2);
        assertDate(clock, 14, 1901, 2);
    }

    /**
     * Tests date conversion when a year does not contain twelve equal tick
     * intervals.
     */
    @Test
    public void testDateConversionWithFewerThanTwelveTicksPerYear() {
        Clock clock = new Clock(1900, 10, Time.ZERO);

        assertEquals(0, clock.getMonth(new Time(0)));
        assertEquals(10, clock.getMonth(new Time(9)));
        assertDate(clock, 9, 1900, 10);
        assertDate(clock, 10, 1901, 0);

        clock = new Clock(1900, 10, new Time(9));
        assertTrue(clock.isLastTickOfMonth());
    }

    /**
     * Tests month boundaries when the number of ticks per year is not evenly
     * divisible by twelve.
     */
    @Test
    public void testIsLastTickOfMonthWithUnevenTickIntervals() {
        Clock clock = new Clock(1900, 100, new Time(7));
        assertFalse(clock.isLastTickOfMonth());

        clock = new Clock(1900, 100, new Time(8));
        assertTrue(clock.isLastTickOfMonth());

        clock = new Clock(1900, 100, new Time(9));
        assertEquals(1, clock.getCurrentMonth());
        assertFalse(clock.isLastTickOfMonth());

        clock = new Clock(1900, 100, new Time(99));
        assertTrue(clock.isLastTickOfMonth());
        assertTrue(clock.isLastTickOfYear());
    }

    /**
     * Tests advance time behavior.
     */
    @Test
    public void testAdvanceTime() {
        Clock clock = new Clock(1900, 100, Time.ZERO);
        Time newTime = new Time(clock.getCurrentTime(), 100);
        clock.advanceTimeTo(newTime);
        assertEquals(newTime, clock.getCurrentTime());
        assertEquals(0, newTime.compareTo(clock.getCurrentTime()));
    }

    /**
     * Asserts the year and the zero-based month of a time.
     *
     * @param clock the clock
     * @param ticks the time in ticks
     * @param year the expected year
     * @param month the expected month, from 0 for January
     */
    private static void assertDate(Clock clock, int ticks, int year, int month) {
        assertEquals(year, clock.getYear(new Time(ticks)));
        assertEquals(month, clock.getMonth(new Time(ticks)));
    }
}
