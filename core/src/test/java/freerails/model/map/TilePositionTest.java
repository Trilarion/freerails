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

package freerails.model.map;

import freerails.util.geometry.IntPoint2D;
import freerails.util.TestUtils;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Test for TilePosition.
 */
public class TilePositionTest {

    /**
     * Tests validation behavior.
     */
    @Test
    public void testValidation() {
        assertTrue(TilePosition.MAX_COORDINATE < 70000);
        assertTrue(TilePosition.MAX_COORDINATE > 10000);
        assertEquals(TilePosition.MAX_DIRECTION, 7);

        new TilePosition(new IntPoint2D(0, 0), TileTransition.EAST);
        new TilePosition(new IntPoint2D(TilePosition.MAX_COORDINATE, TilePosition.MAX_COORDINATE),
                TileTransition.NORTH_WEST);

        TestUtils.assertThrows(IllegalArgumentException.class,
                () -> new TilePosition(new IntPoint2D(-1, 0), TileTransition.EAST));
        TestUtils.assertThrows(IllegalArgumentException.class,
                () -> new TilePosition(new IntPoint2D(0, -1), TileTransition.EAST));
        TestUtils.assertThrows(IllegalArgumentException.class,
                () -> new TilePosition(
                        new IntPoint2D(TilePosition.MAX_COORDINATE + 1, TilePosition.MAX_COORDINATE),
                        TileTransition.NORTH_WEST));
        TestUtils.assertThrows(IllegalArgumentException.class,
                () -> new TilePosition(
                        new IntPoint2D(TilePosition.MAX_COORDINATE, TilePosition.MAX_COORDINATE + 1),
                        TileTransition.NORTH_WEST));
    }

    /**
     * Tests to int behavior.
     */
    @Test
    public void testToInt() {
        TilePosition p1 = new TilePosition(new IntPoint2D(10, 20), TileTransition.NORTH);
        TilePosition p2 = new TilePosition(new IntPoint2D(10, 30), TileTransition.NORTH);
        assertTrue(p1.toInt() != p2.toInt());
    }

    /**
     * Tests set values from int behavior.
     */
    @Test
    public void testSetValuesFromInt() {
        TilePosition p1 = new TilePosition(new IntPoint2D(10, 20), TileTransition.NORTH);

        int i = p1.toInt();
        TilePosition p2 = new TilePosition(new IntPoint2D(60, 70), TileTransition.EAST);
        assertNotEquals(p1, p2);
        p2.setValuesFromInt(i);

        assertEquals(p1, p2);

        TileTransition v = TileTransition.getInstance(7); // 7 is the maximum vector number.

        p1 = new TilePosition(new IntPoint2D(TilePosition.MAX_COORDINATE, TilePosition.MAX_COORDINATE), v);
        p2.setValuesFromInt(p1.toInt());
        assertEquals(p1, p2);
    }

    /**
     * Tests equals object behavior.
     */
    @Test
    public void testEqualsObject() {
        TilePosition p1 = new TilePosition(new IntPoint2D(10, 20), TileTransition.NORTH);
        TilePosition p2 = new TilePosition(new IntPoint2D(10, 20), TileTransition.NORTH);
        assertEquals(p1, p2);

        p1 = new TilePosition(new IntPoint2D(10, 50), TileTransition.NORTH);
        p2 = new TilePosition(new IntPoint2D(10, 20), TileTransition.NORTH);

        assertFalse(p1.equals(p2));
    }

}