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

package freerails.client.format;

import freerails.model.simulation.Clock;
import freerails.model.simulation.Time;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests the display format of game dates.
 */
public class GameDateFormatterTest {

    /**
     * Tests month and year with twelve ticks per year.
     */
    @Test
    public void testMonthAndYear() {
        Clock clock = new Clock(1900, 12, Time.ZERO);
        assertEquals("Jan 1900", GameDateFormatter.format(clock, new Time(0)));
        assertEquals("Feb 1900", GameDateFormatter.format(clock, new Time(1)));
        assertEquals("Mar 1900", GameDateFormatter.format(clock, new Time(2)));
        assertEquals("Mar 1901", GameDateFormatter.format(clock, new Time(14)));
    }

    /**
     * Tests dates when a year has fewer than twelve ticks.
     */
    @Test
    public void testFewerThanTwelveTicksPerYear() {
        Clock clock = new Clock(1900, 10, Time.ZERO);
        assertEquals("Nov 1900", GameDateFormatter.format(clock, new Time(9)));
        assertEquals("Jan 1901", GameDateFormatter.format(clock, new Time(10)));
    }

    /**
     * Tests that the current date of the clock is formatted.
     */
    @Test
    public void testCurrentDate() {
        assertEquals("Apr 1850", GameDateFormatter.format(new Clock(1850, 12, new Time(3))));
    }
}
