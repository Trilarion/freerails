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
 * Tests integer two-dimensional point behavior.
 */
public class IntPoint2DTest {

    /**
     * Tests constructors and equality behavior.
     */
    @Test
    public void testConstructorsAndEquality() {
        IntPoint2D zero = new IntPoint2D();
        IntPoint2D vector = new IntPoint2D(3, 4);
        IntPoint2D copy = new IntPoint2D(vector);

        assertEquals(IntPoint2D.ZERO, zero);
        assertEquals(vector, copy);
        assertEquals(vector.hashCode(), copy.hashCode());
        assertEquals("(3, 4)", vector.toString());
        assertFalse(vector.equals(null));
        assertFalse(vector.equals("vector"));
    }

    /**
     * Tests arithmetic and pointwise extrema behavior.
     */
    @Test
    public void testArithmeticAndPointwiseExtrema() {
        IntPoint2D first = new IntPoint2D(8, -6);
        IntPoint2D second = new IntPoint2D(2, 3);

        assertEquals(new IntPoint2D(10, -3), IntPoint2D.add(first, second));
        assertEquals(new IntPoint2D(6, -9), IntPoint2D.subtract(first, second));
        assertEquals(new IntPoint2D(5, -9), IntPoint2D.subtract(first, 3));
        assertEquals(new IntPoint2D(16, -18), IntPoint2D.multiply(first, second));
        assertEquals(new IntPoint2D(24, -18), IntPoint2D.multiply(first, 3));
        assertEquals(new IntPoint2D(4, -3), IntPoint2D.divide(first, 2));
        assertEquals(new IntPoint2D(8, 3), IntPoint2D.max(first, second));
        assertEquals(new IntPoint2D(2, -6), IntPoint2D.min(first, second));
    }

    /**
     * Tests coordinate comparisons and awt conversions behavior.
     */
    @Test
    public void testCoordinateComparisonsAndAwtConversions() {
        IntPoint2D vector = new IntPoint2D(3, 4);

        assertTrue(vector.below(new IntPoint2D(4, 5)));
        assertFalse(vector.below(new IntPoint2D(3, 5)));
        assertTrue(vector.belowOrEqual(new IntPoint2D(3, 4)));
        assertFalse(vector.belowOrEqual(new IntPoint2D(2, 5)));
        assertTrue(vector.above(new IntPoint2D(2, 3)));
        assertFalse(vector.above(new IntPoint2D(3, 3)));
        assertTrue(vector.aboveOrEqual(new IntPoint2D(3, 4)));
        assertFalse(vector.aboveOrEqual(new IntPoint2D(4, 3)));
    }

    /**
     * Tests compare to uses y then x behavior.
     */
    @Test
    public void testCompareToUsesYThenX() {
        IntPoint2D sameYLowerX = new IntPoint2D(1, 3);
        IntPoint2D sameYHigherX = new IntPoint2D(2, 3);
        IntPoint2D higherYLowerX = new IntPoint2D(-10, 4);

        assertTrue(sameYLowerX.compareTo(sameYHigherX) < 0);
        assertTrue(sameYHigherX.compareTo(higherYLowerX) < 0);
        assertTrue(higherYLowerX.compareTo(sameYHigherX) > 0);
    }

    /**
     * Tests norm does not overflow behavior.
     */
    @Test
    public void testNormDoesNotOverflow() {
        IntPoint2D vector = new IntPoint2D(Integer.MAX_VALUE, Integer.MAX_VALUE);

        assertEquals(Math.hypot(Integer.MAX_VALUE, Integer.MAX_VALUE), vector.norm(), 0.001);
    }

    /**
     * Tests compare to does not overflow at integer extremes behavior.
     */
    @Test
    public void testCompareToDoesNotOverflowAtIntegerExtremes() {
        IntPoint2D smallest = new IntPoint2D(Integer.MIN_VALUE, Integer.MIN_VALUE);
        IntPoint2D largest = new IntPoint2D(Integer.MAX_VALUE, Integer.MAX_VALUE);

        assertTrue(smallest.compareTo(largest) < 0);
        assertTrue(largest.compareTo(smallest) > 0);
        assertEquals(0, smallest.compareTo(new IntPoint2D(Integer.MIN_VALUE, Integer.MIN_VALUE)));
    }

    /**
     * Tests divide by zero is rejected behavior.
     */
    @Test
    public void testDivideByZeroIsRejected() {
        TestUtils.assertThrows(ArithmeticException.class, () -> IntPoint2D.divide(new IntPoint2D(1, 2), 0));
    }
}
