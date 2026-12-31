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

package freerails.client.render.asset;

import freerails.util.geometry.IntPoint2D;
import org.junit.jupiter.api.Test;


import java.awt.image.BufferedImage;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests map coordinate adapter behavior.
 */
public class TileGeometryTest {

    /**
     * Tests bundled tile set metadata behavior.
     */
    @Test
    public void testBundledTileSetMetadata() {
        assertEquals(48, TileSetMetadata.loadDefault().tilePixelSize());
        assertEquals(TileSetMetadata.loadDefault().tilePixelSize(), ZoomLevel.CLOSE.tileSize());
    }

    /**
     * Tests converts tile and fixed point model coordinates to pixels behavior.
     */
    @Test
    public void testConvertsTileAndFixedPointModelCoordinatesToPixels() {
        assertEquals(new IntPoint2D(48, 96), ZoomLevel.CLOSE.geometry().tileOrigin(new IntPoint2D(1, 2)));
        assertEquals(new IntPoint2D(24, 48), ZoomLevel.CLOSE.geometry().modelToPixel(new IntPoint2D(50, 100)));
        assertEquals(38, ZoomLevel.CLOSE.geometry().modelDistanceToPixel(80));
    }

    /** Tests the tile sizes of the zoom levels, which fit the images scaled by halves. */
    @Test
    public void testZoomLevels() {
        assertEquals(48, ZoomLevel.CLOSE.tileSize());
        assertEquals(24, ZoomLevel.MEDIUM.tileSize());
        assertEquals(12, ZoomLevel.FAR.tileSize());
        assertEquals(new IntPoint2D(12, 24), ZoomLevel.FAR.geometry().tileOrigin(new IntPoint2D(1, 2)));
        assertEquals(new IntPoint2D(12, 24), ZoomLevel.MEDIUM.geometry().modelToPixel(new IntPoint2D(50, 100)));
    }

    /** Tests that zooming stops at the closest and the farthest level. */
    @Test
    public void testNextZoomLevels() {
        assertEquals(ZoomLevel.CLOSE, ZoomLevel.CLOSE.in());
        assertEquals(ZoomLevel.MEDIUM, ZoomLevel.CLOSE.out());
        assertEquals(ZoomLevel.MEDIUM, ZoomLevel.FAR.in());
        assertEquals(ZoomLevel.FAR, ZoomLevel.FAR.out());
    }

    /** Tests that a scaled image has the right size, stays opaque up to its edges, and averages colors. */
    @Test
    public void testZoomedImage() {
        BufferedImage image = new BufferedImage(48, 48, BufferedImage.TYPE_INT_ARGB);
        for (int x = 0; x < 48; x++) {
            for (int y = 0; y < 48; y++) {
                image.setRGB(x, y, x % 2 == 0 ? 0xff000000 : 0xff808080);
            }
        }

        BufferedImage far = (BufferedImage) new ZoomedImage(image).at(ZoomLevel.FAR);

        assertEquals(12, far.getWidth());
        assertEquals(12, far.getHeight());
        for (int x = 0; x < 12; x++) {
            for (int y = 0; y < 12; y++) {
                assertEquals(0xff, far.getRGB(x, y) >>> 24);
                assertEquals(0x40, far.getRGB(x, y) & 0xff, 2);
            }
        }
    }
}
