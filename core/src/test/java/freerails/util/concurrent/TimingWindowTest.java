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

package freerails.util.concurrent;

import freerails.util.TestUtils;
import freerails.util.concurrent.TimingWindow.Summary;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests the sums of the values of the last seconds.
 */
public class TimingWindowTest {

    private static final long SECOND = 1_000_000_000L;
    /** Before zero, where {@link System#nanoTime()} may start. */
    private static final long START = -3 * SECOND;

    private final TimingWindow window = new TimingWindow(Duration.ofSeconds(10));

    /** Tests that an empty window has the empty summary. */
    @Test
    public void testEmpty() {
        assertEquals(Summary.NONE, window.summary(START));
        TestUtils.assertThrows(IllegalArgumentException.class, () -> new TimingWindow(Duration.ZERO));
    }

    /** Tests the count, average, maximum, and rate, across time zero. */
    @Test
    public void testSumsUp() {
        for (int i = 0; i <= 8; i++) {
            window.add(i, START + i * SECOND);
        }

        Summary summary = window.summary(START + 8 * SECOND);
        assertEquals(9, summary.count());
        assertEquals(4, summary.average(), 1e-9);
        assertEquals(8, summary.maximum(), 0);
        assertEquals(9 / 8.0, summary.perSecond(), 1e-9);
    }

    /** Tests that values drop out after the length of the window. */
    @Test
    public void testOldValuesDropOut() {
        window.add(100, START);
        window.add(2, START + 5 * SECOND);

        assertEquals(100, window.summary(START + 9 * SECOND).maximum(), 0);
        assertEquals(2, window.summary(START + 10 * SECOND).maximum(), 0);
        assertEquals(Summary.NONE, window.summary(START + 60 * SECOND));

        window.add(3, START + 60 * SECOND);
        assertEquals(1, window.summary(START + 60 * SECOND).count());
    }

    /** Tests the summary of two windows. */
    @Test
    public void testPlus() {
        Summary sum = new Summary(1, 10, 10, 1).plus(new Summary(3, 2, 4, 3));

        assertEquals(new Summary(4, 4, 10, 4), sum);
        assertEquals(Summary.NONE, Summary.NONE.plus(Summary.NONE));
    }
}
