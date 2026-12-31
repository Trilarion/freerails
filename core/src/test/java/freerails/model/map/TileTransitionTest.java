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

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Test for TileTransition.
 */
public class TileTransitionTest {

    /**
     * Tests get direction behavior.
     */
    @Test
    public void testGetDirection() {
        double d = 0;
        assertEquals(TileTransition.NORTH.getDirection(), d);
        d = 2 * Math.PI / 8 * 1;
        assertEquals(TileTransition.NORTH_EAST.getDirection(), d);
    }

    /**
     * Tests get nearest vector behavior.
     */
    @Test
    public void testGetNearestVector() {
        // Each vector should be the nearest to itself!
        TileTransition[] vectors = TileTransition.getTransitions();

        for (TileTransition v : vectors) {
            TileTransition v2 = TileTransition.getNearestVector(v.deltaX, v.deltaY);
            assertEquals(v, v2);
        }

        assertNearest(TileTransition.NORTH, 0, -1);
        assertNearest(TileTransition.NORTH, 0, -99);
        assertNearest(TileTransition.NORTH, 2, -5);
        assertNearest(TileTransition.NORTH, -2, -5);
        assertNearest(TileTransition.SOUTH, 2, 5);
        assertNearest(TileTransition.WEST, -5, -1);
        assertNearest(TileTransition.SOUTH_WEST, -4, 3);
        assertNearest(TileTransition.NORTH_EAST, 10, -6);
        assertNearest(TileTransition.NORTH_EAST, 10, -6);
    }

    /**
     * Asserts nearest.
     * @param v the v to use in the test.
     * @param dx the dx to use in the test.
     * @param dy the dy to use in the test.
     */
    private void assertNearest(TileTransition v, int dx, int dy) {
        TileTransition v2 = TileTransition.getNearestVector(dx, dy);
        assertEquals(v, v2);
    }

    /**
     * Tests get new template number behavior.
     */
    @Test
    public void testGetNewTemplateNumber() {
        assertEquals(1, TileTransition.NORTH.get8bitTemplate());
        assertEquals(2, TileTransition.NORTH_EAST.get8bitTemplate());
        assertEquals(4, TileTransition.EAST.get8bitTemplate());
    }
}