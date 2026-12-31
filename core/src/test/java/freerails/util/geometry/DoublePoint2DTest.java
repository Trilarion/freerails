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
 * Tests double-precision two-dimensional point behavior.
 */
public class DoublePoint2DTest {

    @Test
    public void testConstructorsAndEquality() {
        DoublePoint2D zero = new DoublePoint2D(0.0, 0.0);
        DoublePoint2D vector = new DoublePoint2D(3.5, 4.25);
        DoublePoint2D copy = new DoublePoint2D(vector);

        assertEquals(DoublePoint2D.ZERO, zero);
        assertEquals(vector, copy);
        assertEquals(vector.hashCode(), copy.hashCode());
        assertEquals("(3.5, 4.25)", vector.toString());
    }

    @Test
    public void testArithmeticAndPointwiseExtrema() {
        DoublePoint2D first = new DoublePoint2D(8.5, -6.25);
        DoublePoint2D second = new DoublePoint2D(2.0, 3.5);

        assertEquals(new DoublePoint2D(10.5, -2.75), DoublePoint2D.add(first, second));
        assertEquals(new DoublePoint2D(6.5, -9.75), DoublePoint2D.subtract(first, second));
        assertEquals(new DoublePoint2D(5.5, -9.25), DoublePoint2D.subtract(first, 3.0));
        assertEquals(new DoublePoint2D(17.0, -21.875), DoublePoint2D.multiply(first, second));
        assertEquals(new DoublePoint2D(21.25, -15.625), DoublePoint2D.multiply(first, 2.5));
        assertEquals(new DoublePoint2D(4.25, -3.125), DoublePoint2D.divide(first, 2.0));
        assertEquals(new DoublePoint2D(8.5, 3.5), DoublePoint2D.max(first, second));
        assertEquals(new DoublePoint2D(2.0, -6.25), DoublePoint2D.min(first, second));
    }

    @Test
    public void testCoordinateComparisons() {
        DoublePoint2D vector = new DoublePoint2D(3.5, 4.25);

        assertTrue(vector.below(new DoublePoint2D(4.0, 5.0)));
        assertFalse(vector.below(new DoublePoint2D(3.5, 5.0)));
        assertTrue(vector.belowOrEqual(new DoublePoint2D(3.5, 4.25)));
        assertFalse(vector.belowOrEqual(new DoublePoint2D(2.0, 5.0)));
        assertTrue(vector.above(new DoublePoint2D(2.5, 3.0)));
        assertFalse(vector.above(new DoublePoint2D(3.5, 3.0)));
        assertTrue(vector.aboveOrEqual(new DoublePoint2D(3.5, 4.25)));
        assertFalse(vector.aboveOrEqual(new DoublePoint2D(4.0, 3.0)));
    }

    @Test
    public void testNormDoesNotOverflow() {
        DoublePoint2D vector = new DoublePoint2D(Double.MAX_VALUE, Double.MAX_VALUE);

        assertEquals(Math.hypot(Double.MAX_VALUE, Double.MAX_VALUE), vector.norm(), 0.0);
    }

    @Test
    public void testDivisionUsesFloatingPointSemantics() {
        DoublePoint2D result = DoublePoint2D.divide(new DoublePoint2D(1.0, 2.0), 0.0);

        assertEquals(Double.POSITIVE_INFINITY, result.x());
        assertEquals(Double.POSITIVE_INFINITY, result.y());
    }
}
