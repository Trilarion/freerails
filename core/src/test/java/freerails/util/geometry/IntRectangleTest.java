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

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests {@link IntRectangle}.
 */
public class IntRectangleTest {

    /**
     * Tests that only rectangles with a positive width and height cover cells.
     */
    @Test
    public void testIsEmpty() {
        assertFalse(new IntRectangle(0, 0, 1, 1).isEmpty());
        assertTrue(new IntRectangle(0, 0, 0, 1).isEmpty());
        assertTrue(new IntRectangle(0, 0, 1, 0).isEmpty());
        assertTrue(new IntRectangle(0, 0, -1, 1).isEmpty());
    }

    /**
     * Tests the overlap of overlapping, contained and separate rectangles.
     */
    @Test
    public void testIntersection() {
        IntRectangle map = new IntRectangle(0, 0, 10, 8);
        assertEquals(new IntRectangle(0, 0, 3, 2), map.intersection(new IntRectangle(-2, -1, 5, 3)));
        assertEquals(new IntRectangle(2, 3, 4, 4), map.intersection(new IntRectangle(2, 3, 4, 4)));
        assertEquals(new IntRectangle(8, 6, 2, 2), map.intersection(new IntRectangle(8, 6, 5, 5)));
        assertTrue(map.intersection(new IntRectangle(20, 20, 3, 3)).isEmpty());
    }

    /**
     * Tests the bounding rectangle, including that empty rectangles are ignored.
     */
    @Test
    public void testUnion() {
        IntRectangle a = new IntRectangle(1, 1, 2, 2);
        IntRectangle b = new IntRectangle(4, 0, 1, 5);
        assertEquals(new IntRectangle(1, 0, 4, 5), a.union(b));
        assertEquals(a.union(b), b.union(a));
        IntRectangle empty = new IntRectangle(100, 100, 0, 0);
        assertEquals(a, a.union(empty));
        assertEquals(a, empty.union(a));
    }
}
