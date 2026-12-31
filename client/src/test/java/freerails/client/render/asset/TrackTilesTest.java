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
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */

package freerails.client.render.asset;

import org.junit.jupiter.api.Test;

import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Tests the index and the sheets of the track tiles.
 */
public class TrackTilesTest {

    private static final String INDEX = """
            {"columns": 2, "tiles": {"my track": ["10000000", "", "00000001", "10001000"]}}""";

    /** Tests that the name of a configuration starts with the lowest bit. */
    @Test
    public void testConfigurationNameStartsWithTheLowestBit() {
        assertEquals("10000000", TrackTiles.configurationName(1));
        assertEquals("00000001", TrackTiles.configurationName(128));
    }

    /**
     * Tests that a tile is cut out of the cell the index names and scaled.
     * @throws IOException if the index or the tile cannot be loaded
     */
    @Test
    public void testTileIsCutOutOfItsCell() throws IOException {
        BufferedImage sheet = new BufferedImage(8, 8, BufferedImage.TYPE_INT_ARGB);
        int color = 0xff336699;
        for (int y = 4; y < 8; y++) {
            for (int x = 4; x < 8; x++) {
                sheet.setRGB(x, y, color);
            }
        }
        ImageLoader imageLoader = new ImageLoader(ImageLoader.GRAPHICS_PATH);
        imageLoader.setImage("track/my_track.png", sheet);
        TrackTiles tiles = load(INDEX);

        assertEquals(color, pixel(tiles.getTile(imageLoader, "my track", 0b00010001, 4)));
        assertEquals(color, pixel(tiles.getTile(imageLoader, "my track", 0b00010001, 8)));
        assertEquals(0, pixel(tiles.getTile(imageLoader, "my track", 0b10000000, 4)));
        assertEquals(8, tiles.getTile(imageLoader, "my track", 1, 8).getWidth(null));
    }

    /**
     * Tests that a tile missing in the index, or in a sheet that is too small, is reported.
     * @throws IOException if the index cannot be loaded
     */
    @Test
    public void testMissingTilesAreReported() throws IOException {
        ImageLoader imageLoader = new ImageLoader(ImageLoader.GRAPHICS_PATH);
        imageLoader.setImage("track/my_track.png", new BufferedImage(8, 4, BufferedImage.TYPE_INT_ARGB));
        TrackTiles tiles = load(INDEX);

        assertFails(() -> tiles.getTile(imageLoader, "my track", 2, 4));
        assertFails(() -> tiles.getTile(imageLoader, "other track", 1, 4));
        assertFails(() -> tiles.getTile(imageLoader, "my track", 128, 4));
    }

    /** Tests that an invalid index is rejected. */
    @Test
    public void testInvalidIndexIsRejected() {
        assertFails(() -> load(""));
        assertFails(() -> load("[]"));
        assertFails(() -> load("{\"columns\": 8}"));
        assertFails(() -> load("{\"tiles\": {}}"));
    }

    private static TrackTiles load(String json) throws IOException {
        return TrackTiles.load(new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8)));
    }

    /** Returns the color in the middle of an image. */
    private static int pixel(Image image) {
        BufferedImage buffered = (BufferedImage) image;
        return buffered.getRGB(buffered.getWidth() / 2, buffered.getHeight() / 2);
    }

    private static void assertFails(Action action) {
        try {
            action.run();
        } catch (IOException expected) {
            return;
        }
        fail("An IOException is expected.");
    }

    /** Something that may fail. */
    private interface Action {

        /**
         * Runs the action.
         * @throws IOException if it fails
         */
        void run() throws IOException;
    }
}
