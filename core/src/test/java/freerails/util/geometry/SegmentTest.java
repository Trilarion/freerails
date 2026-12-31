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

package freerails.util.geometry;

import freerails.util.TestUtils;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * Tests segment behavior.
 */
public class SegmentTest {

    /**
     * Tests get length behavior.
     */
    @Test
    public void testGetLength() {
        Segment line = new Segment(IntPoint2D.ZERO, new IntPoint2D(100, 0));
        assertEquals(100, line.getLength(), 0.1);
    }

    /**
     * Tests length does not overflow for extreme coordinates behavior.
     */
    @Test
    public void testLengthDoesNotOverflowForExtremeCoordinates() {
        Segment line = new Segment(new IntPoint2D(Integer.MIN_VALUE, Integer.MIN_VALUE),
                new IntPoint2D(Integer.MAX_VALUE, Integer.MAX_VALUE));

        assertEquals(6_074_000_998.537885, line.getLength(), 0.001);
    }

    /**
     * Tests endpoints must not be null behavior.
     */
    @Test
    public void testEndpointsMustNotBeNull() {
        TestUtils.assertThrows(NullPointerException.class, () -> new Segment(null, IntPoint2D.ZERO));
        TestUtils.assertThrows(NullPointerException.class, () -> new Segment(IntPoint2D.ZERO, null));
    }

    /**
     * Tests equality hash code and endpoint accessors behavior.
     */
    @Test
    public void testEqualityHashCodeAndEndpointAccessors() {
        IntPoint2D start = new IntPoint2D(1, 2);
        IntPoint2D end = new IntPoint2D(4, 6);
        Segment segment = new Segment(start, end);
        Segment equal = new Segment(new IntPoint2D(1, 2), new IntPoint2D(4, 6));

        assertSame(start, segment.a());
        assertSame(end, segment.b());
        assertEquals(segment, segment);
        assertEquals(segment, equal);
        assertEquals(segment.hashCode(), equal.hashCode());
        assertFalse(segment.equals(null));
        assertFalse(segment.equals("segment"));
        assertFalse(segment.equals(new Segment(end, start)));
        assertEquals("((1, 2), (4, 6))", segment.toString());
    }
}