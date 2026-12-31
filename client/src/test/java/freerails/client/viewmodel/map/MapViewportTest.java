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

import freerails.client.render.asset.ZoomLevel;
import freerails.util.geometry.IntPoint2D;
import freerails.util.geometry.IntRectangle;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests the scrolling arithmetic of {@link MapViewport} and the tiles of {@link MapGeometry}.
 */
public class MapViewportTest {

    private static final IntPoint2D MAP = new IntPoint2D(1000, 600);

    /** Tests the visible pixels at both ends of the scroll range and for a map that fits. */
    @Test
    public void testVisibleArea() {
        assertEquals(new IntRectangle(0, 0, 200, 100), new MapViewport(200, 100, 0, 0).visibleArea(MAP));
        assertEquals(new IntRectangle(800, 500, 200, 100), new MapViewport(200, 100, 1, 1).visibleArea(MAP));
        assertEquals(new IntRectangle(0, 0, 1000, 600), new MapViewport(2000, 700, 1, 1).visibleArea(MAP));
    }

    /** Tests centering on a point, which stops at the map's edges. */
    @Test
    public void testCenteredOn() {
        MapViewport viewport = new MapViewport(200, 100, 0, 0);

        assertEquals(new IntRectangle(400, 250, 200, 100), viewport.centeredOn(500, 300, MAP).visibleArea(MAP));
        assertEquals(new IntRectangle(0, 500, 200, 100), viewport.centeredOn(10, 590, MAP).visibleArea(MAP));
    }

    /** Tests that dragging the map moves the visible area the other way. */
    @Test
    public void testDraggedBy() {
        MapViewport viewport = new MapViewport(200, 100, 0, 0).centeredOn(500, 300, MAP);

        assertEquals(new IntRectangle(350, 270, 200, 100), viewport.draggedBy(50, -20, MAP).visibleArea(MAP));
    }

    /** Tests that zooming keeps a point of the map in place. */
    @Test
    public void testZoomedAround() {
        MapViewport viewport = new MapViewport(200, 100, 0, 0).centeredOn(500, 300, MAP);
        IntPoint2D half = new IntPoint2D(500, 300);

        // The point is 50 pixels right of and 30 below the corner at (400, 250), before and after.
        assertEquals(new IntRectangle(175, 110, 200, 100),
                viewport.zoomedAround(450, 280, MAP, half).visibleArea(half));
        MapViewport smaller = viewport.zoomedAround(450, 280, MAP, half);
        assertEquals(new IntRectangle(400, 250, 200, 100),
                smaller.zoomedAround(225, 140, half, MAP).visibleArea(MAP));
    }

    /** Tests zooming at an edge, where the map cannot scroll far enough. */
    @Test
    public void testZoomedAroundStopsAtTheEdge() {
        IntPoint2D half = new IntPoint2D(500, 300);
        MapViewport corner = new MapViewport(200, 100, 0, 0);

        assertEquals(new IntRectangle(0, 0, 200, 100), corner.zoomedAround(150, 90, MAP, half).visibleArea(half));
    }

    /** Tests zooming out to a map that fits, and in again from it, where it has a margin. */
    @Test
    public void testZoomedAroundWithMapThatFits() {
        IntPoint2D small = new IntPoint2D(100, 60);
        MapViewport viewport = new MapViewport(200, 100, 0.5, 0.5);

        assertEquals(new IntRectangle(0, 0, 100, 60), viewport.zoomedAround(500, 300, MAP, small).visibleArea(small));
        // The point (10, 6) is at (60, 26) of the viewport, because the margins are 50 and 20.
        assertEquals(new IntRectangle(40, 34, 200, 100),
                new MapViewport(200, 100, 0, 0).zoomedAround(10, 6, small, MAP).visibleArea(MAP));
    }

    /** Tests the tiles under points of the detailed and the overview map. */
    @Test
    public void testTilesUnderPoints() {
        MapGeometry geometry = new MapGeometry(new IntPoint2D(20, 20), ZoomLevel.CLOSE, 2);

        assertEquals(new IntPoint2D(2, 4), geometry.tileAt(96 + 22, 144 + 72));
        assertEquals(new IntPoint2D(3, 5), geometry.tileOnOverview(7, 11));
        assertEquals(new IntPoint2D(2, 4), geometry.at(ZoomLevel.FAR).tileAt(24 + 5, 48 + 11));
        assertEquals(new IntPoint2D(240, 240), geometry.at(ZoomLevel.FAR).pixels());
    }
}
