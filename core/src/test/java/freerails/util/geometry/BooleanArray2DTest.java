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
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests boolean array behavior.
 */
public class BooleanArray2DTest {

    /**
     * Tests typed storage, row-major coordinates, and dimensions.
     */
    @Test
    public void testStoresValuesByColumnAndRowAndReportsSize() {
        BooleanArray2D array = new BooleanArray2D(3, 2);

        assertFalse(array.get(0, 0));
        array.set(2, 1, true);
        array.set(1, 0, true);

        assertTrue(array.get(2, 1));
        assertTrue(array.get(1, 0));
        assertFalse(array.get(0, 1));
        assertEquals(3, array.getWidth());
        assertEquals(2, array.getHeight());
        assertEquals(new IntPoint2D(3, 2), array.getSize());
    }

    /**
     * Tests equality and hash code include dimensions and contents.
     */
    @Test
    public void testEqualityAndHashCodeIncludeDimensionsAndContents() {
        BooleanArray2D first = new BooleanArray2D(2, 2);
        BooleanArray2D equal = new BooleanArray2D(2, 2);
        BooleanArray2D differentContents = new BooleanArray2D(2, 2);
        BooleanArray2D differentDimensions = new BooleanArray2D(1, 2);

        first.set(1, 1, true);
        equal.set(1, 1, true);
        differentContents.set(0, 0, true);

        assertEquals(first, first);
        assertEquals(first, equal);
        assertEquals(first.hashCode(), equal.hashCode());
        assertFalse(first.equals(differentContents));
        assertFalse(first.equals(differentDimensions));
        assertFalse(first.equals(null));
        assertFalse(first.equals("array"));
        assertFalse(first.equals(new IntArray2D(2, 2)));
    }

    /**
     * Tests rejection of invalid dimensions.
     */
    @Test
    public void testRejectsInvalidDimensions() {
        assertInvalidDimensions(-1, 2);
        assertInvalidDimensions(2, -1);
        assertInvalidDimensions(Integer.MAX_VALUE, 2);
    }

    /**
     * Tests that zero-sized dimensions are allowed.
     */
    @Test
    public void testZeroSizedDimensionIsAllowed() {
        BooleanArray2D array = new BooleanArray2D(0, 5);

        assertEquals(0, array.getWidth());
        assertEquals(5, array.getHeight());
    }

    /**
     * Tests rejection of coordinates outside the array.
     */
    @Test
    public void testCoordinatesOutsideArrayAreRejected() {
        BooleanArray2D array = new BooleanArray2D(2, 2);
        assertInvalidCoordinate(array, -1, 0);
        assertInvalidCoordinate(array, 2, 0);
        assertInvalidCoordinate(array, 0, -1);
        assertInvalidCoordinate(array, 0, 2);
        assertInvalidSetCoordinate(array, -1, 0);
    }

    /**
     * Asserts that invalid dimensions are rejected.
     *
     * @param width the array width
     * @param height the array height
     */
    private void assertInvalidDimensions(int width, int height) {
        TestUtils.assertThrows(IllegalArgumentException.class, () -> new BooleanArray2D(width, height));
    }

    /**
     * Asserts that an invalid coordinate is rejected when reading.
     *
     * @param array the array to use in the test
     * @param x the column
     * @param y the row
     */
    private void assertInvalidCoordinate(BooleanArray2D array, int x, int y) {
        TestUtils.assertThrows(IndexOutOfBoundsException.class, () -> array.get(x, y));
    }

    /**
     * Asserts that an invalid coordinate is rejected when writing.
     *
     * @param array the array to use in the test
     * @param x the column
     * @param y the row
     */
    private void assertInvalidSetCoordinate(BooleanArray2D array, int x, int y) {
        TestUtils.assertThrows(IndexOutOfBoundsException.class, () -> array.set(x, y, true));
    }
}
