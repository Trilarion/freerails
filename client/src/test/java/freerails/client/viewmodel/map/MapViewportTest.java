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

package freerails.client.viewmodel.map;

import freerails.util.geometry.IntPoint2D;
import freerails.util.geometry.IntRectangle;
import junit.framework.TestCase;

/**
 * Tests the scrolling arithmetic of {@link MapViewport} and the tiles of {@link MapGeometry}.
 */
public class MapViewportTest extends TestCase {

    private static final IntPoint2D MAP = new IntPoint2D(1000, 600);

    /** Tests the visible pixels at both ends of the scroll range and for a map that fits. */
    public void testVisibleArea() {
        assertEquals(new IntRectangle(0, 0, 200, 100), new MapViewport(200, 100, 0, 0).visibleArea(MAP));
        assertEquals(new IntRectangle(800, 500, 200, 100), new MapViewport(200, 100, 1, 1).visibleArea(MAP));
        assertEquals(new IntRectangle(0, 0, 2000, 700), new MapViewport(2000, 700, 1, 1).visibleArea(MAP));
    }

    /** Tests centering on a point, which stops at the map's edges. */
    public void testCenteredOn() {
        MapViewport viewport = new MapViewport(200, 100, 0, 0);

        assertEquals(new IntRectangle(400, 250, 200, 100), viewport.centeredOn(500, 300, MAP).visibleArea(MAP));
        assertEquals(new IntRectangle(0, 500, 200, 100), viewport.centeredOn(10, 590, MAP).visibleArea(MAP));
    }

    /** Tests that dragging the map moves the visible area the other way. */
    public void testDraggedBy() {
        MapViewport viewport = new MapViewport(200, 100, 0, 0).centeredOn(500, 300, MAP);

        assertEquals(new IntRectangle(350, 270, 200, 100), viewport.draggedBy(50, -20, MAP).visibleArea(MAP));
    }

    /** Tests the tiles under points of the detailed and the overview map. */
    public void testTilesUnderPoints() {
        MapGeometry geometry = new MapGeometry(new IntPoint2D(20, 20), new IntPoint2D(960, 960), 48, 2);

        assertEquals(new IntPoint2D(2, 4), geometry.tileAt(96 + 22, 144 + 72));
        assertEquals(new IntPoint2D(3, 5), geometry.tileOnOverview(7, 11));
    }
}
