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

package freerails.client.render.terrain;

import freerails.client.render.asset.ZoomLevel;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests the pictures of the blocks.
 */
public class BlockPainterTest {

    private TerrainFixture map;

    /**
     * Creates the map.
     *
     * @throws Exception never
     */
    @BeforeEach
    protected void setUp() throws Exception {
        map = new TerrainFixture();
    }

    /**
     * Lets go of the images, because all tests stay in memory until the last one has run.
     *
     * @throws Exception never
     */
    @AfterEach
    protected void tearDown() throws Exception {
        map = null;
    }

    /** Tests that a block looks the same no matter what the painter has drawn before. */
    @Test
    public void testDrawsTheSameAgain() {
        map.fillWithEverything(1);
        for (TerrainStyle style : TerrainStyle.values()) {
            BlockPainter used = painter(style);
            for (ZoomLevel zoom : ZoomLevel.values()) {
                paint(used, zoom, 16, 8);
                assertEquals(0,
                        difference(paint(used, zoom, 0, 0), paint(painter(style), zoom, 0, 0), 0, 0),
                        style + " " + zoom);
            }
        }
    }

    /**
     * Tests that two blocks that overlap by half show the same there, so that no seams can be seen
     * between neighbors.
     */
    @Test
    public void testBlocksFitTogether() {
        for (TerrainStyle style : TerrainStyle.values()) {
            for (ZoomLevel zoom : ZoomLevel.values()) {
                for (int seed = 1; seed <= 2; seed++) {
                    map.fillWithEverything(seed);
                    BlockPainter painter = painter(style);
                    int half = BlockFrame.tilesPerBlock(zoom) / 2;
                    BufferedImage first = paint(painter, zoom, 8, 8);
                    int right = difference(first, paint(painter, zoom, 8 + half, 8), BlockFrame.SIZE / 2, 0);
                    int below = difference(first, paint(painter, zoom, 8, 8 + half), 0, BlockFrame.SIZE / 2);
                    assertTrue(Math.max(right, below) <= 3,
                            style + " " + zoom + " " + seed + ": " + right + ", " + below);
                }
            }
        }
    }

    /** Tests that every kind of terrain can be told from clear land, in every look and zoom level. */
    @Test
    public void testDrawsEveryKind() {
        TerrainKind[] kinds = TerrainKind.values();
        for (TerrainStyle style : TerrainStyle.values()) {
            BlockPainter painter = painter(style);
            for (ZoomLevel zoom : ZoomLevel.values()) {
                int size = BlockFrame.tilesPerBlock(zoom);
                int perRow = size / 4;
                BufferedImage clear = paint(painter, zoom, 8, 8);
                for (int start = 0; start < kinds.length; start += perRow * perRow) {
                    int end = Math.min(kinds.length, start + perRow * perRow);
                    for (int i = start; i < end; i++) {
                        map.setKind(tile(i - start, perRow, true), tile(i - start, perRow, false), kinds[i]);
                    }
                    BufferedImage image = paint(painter, zoom, 8, 8);
                    for (int i = start; i < end; i++) {
                        int x = tile(i - start, perRow, true);
                        int y = tile(i - start, perRow, false);
                        int changed = changedPixels(clear, image, (x - 8) * zoom.tileSize(), (y - 8) * zoom.tileSize(),
                                zoom.tileSize());
                        assertEquals(kinds[i] != TerrainKind.CLEAR, changed > zoom.tileSize() * zoom.tileSize() / 50,
                                style + " " + zoom + " " + kinds[i] + ": " + changed);
                        map.setKind(x, y, TerrainKind.CLEAR);
                    }
                }
            }
        }
    }

    /**
     * Returns the place of a kind on the map, four tiles from the next one.
     *
     * @param i the number of the kind in its block
     * @param perRow the kinds in a row
     * @param column whether the column is asked for, or else the row
     * @return the column or row
     */
    private static int tile(int i, int perRow, boolean column) {
        return 9 + 4 * (column ? i % perRow : i / perRow);
    }

    /** Tests that a changed tile cannot be seen from farther away than the blocks are drawn again. */
    @Test
    public void testChangesHaveALimitedReach() {
        ZoomLevel zoom = ZoomLevel.MEDIUM;
        TerrainKind[] kinds = {TerrainKind.OCEAN, TerrainKind.RIVER, TerrainKind.MOUNTAIN, TerrainKind.DESERT,
                TerrainKind.CITY};
        for (TerrainStyle style : TerrainStyle.values()) {
            BlockPainter painter = painter(style);
            for (int i = 0; i < kinds.length; i++) {
                map.fillWithEverything(10 + i);
                map.setTrack(16, 16, 0);
                map.setKind(16, 16, TerrainKind.CLEAR);
                BufferedImage before = paint(painter, zoom, 8, 8);
                map.setTrack(16, 16, 255);
                BufferedImage withTrack = paint(painter, zoom, 8, 8);
                assertReach(style + " track", before, withTrack, TerrainBlocks.TRACK_REACH);
                map.setKind(16, 16, kinds[i]);
                assertReach(style + " " + kinds[i], before, paint(painter, zoom, 8, 8), TerrainBlocks.TERRAIN_REACH);
            }
        }
    }

    /**
     * Asserts that two pictures of the block at tile 8, 8 differ, but only near tile 16, 16.
     *
     * @param message what is tested
     * @param before the first picture
     * @param after the second picture
     * @param reach the number of tiles around that tile that may differ
     */
    private static void assertReach(String message, BufferedImage before, BufferedImage after, int reach) {
        int tileSize = ZoomLevel.MEDIUM.tileSize();
        int from = (8 - reach) * tileSize;
        int to = (9 + reach) * tileSize;
        boolean changed = false;
        for (int y = 0; y < BlockFrame.SIZE; y++) {
            for (int x = 0; x < BlockFrame.SIZE; x++) {
                int difference = difference(before.getRGB(x, y), after.getRGB(x, y));
                changed |= difference > 0;
                if (x < from || y < from || x >= to || y >= to) {
                    assertTrue(difference <= 2, message + " at " + x + ", " + y + ": " + difference);
                }
            }
        }
        assertTrue(changed, message);
    }

    /**
     * Creates a painter.
     *
     * @param style the look
     * @return the painter
     */
    private static BlockPainter painter(TerrainStyle style) {
        return new BlockPainter(style, new PainterResources(style));
    }

    /**
     * Draws a block.
     *
     * @param painter draws it
     * @param zoom the zoom level
     * @param x the first column
     * @param y the first row
     * @return the picture
     */
    private BufferedImage paint(BlockPainter painter, ZoomLevel zoom, int x, int y) {
        TerrainSnapshot terrain = map.snapshot(x, y, BlockFrame.tilesPerBlock(zoom));
        return painter.paintObjects(painter.paintGround(terrain, zoom, x, y), terrain, zoom, x, y);
    }

    /**
     * Returns the largest difference of a color component where two pictures overlap.
     *
     * @param first the first picture
     * @param second the second picture
     * @param shiftX how far the second one lies to the right
     * @param shiftY how far the second one lies below
     * @return the difference, 0 to 255
     */
    private static int difference(BufferedImage first, BufferedImage second, int shiftX, int shiftY) {
        int largest = 0;
        for (int y = shiftY; y < BlockFrame.SIZE; y++) {
            for (int x = shiftX; x < BlockFrame.SIZE; x++) {
                largest = Math.max(largest, difference(first.getRGB(x, y), second.getRGB(x - shiftX, y - shiftY)));
            }
        }
        return largest;
    }

    /**
     * Counts the pixels of a tile that differ clearly.
     *
     * @param first the first picture
     * @param second the second picture
     * @param left the left edge of the tile
     * @param top the upper edge of the tile
     * @param size the size of the tile
     * @return the number of pixels
     */
    private static int changedPixels(BufferedImage first, BufferedImage second, int left, int top, int size) {
        int count = 0;
        for (int y = top; y < top + size; y++) {
            for (int x = left; x < left + size; x++) {
                if (difference(first.getRGB(x, y), second.getRGB(x, y)) > 3) {
                    count++;
                }
            }
        }
        return count;
    }

    /**
     * Returns the largest difference of a component of two colors.
     *
     * @param first the first color
     * @param second the second color
     * @return the difference, 0 to 255
     */
    private static int difference(int first, int second) {
        int largest = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            largest = Math.max(largest, Math.abs((first >> shift & 255) - (second >> shift & 255)));
        }
        return largest;
    }
}
