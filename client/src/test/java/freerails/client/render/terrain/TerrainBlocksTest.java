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
import freerails.util.geometry.IntRectangle;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.ExecutorService;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests when the blocks of the terrain are drawn. The drawing runs when a test wants it to.
 */
public class TerrainBlocksTest {

    private static final Rectangle ONE_BLOCK = new Rectangle(0, 0, 384, 384);

    private TerrainFixture map;
    private final Deque<Runnable> tasks = new ArrayDeque<>();
    private TerrainBlocks terrain;

    /**
     * Creates the map.
     *
     * @throws Exception never
     */
    @BeforeEach
    protected void setUp() throws Exception {
        map = new TerrainFixture();
        terrain = new TerrainBlocks(map.world, TerrainStyle.NATURAL, tasks::add);
    }

    /**
     * Lets go of the images, because all tests stay in memory until the last one has run.
     *
     * @throws Exception never
     */
    @AfterEach
    protected void tearDown() throws Exception {
        map = null;
        terrain = null;
        tasks.clear();
    }

    /**
     * Draws until nothing is left to do.
     *
     * @return the areas that changed, in the order in which they were drawn
     */
    private List<Rectangle> drawAll() {
        List<Rectangle> areas = new ArrayList<>();
        while (!tasks.isEmpty()) {
            tasks.poll().run();
            areas.addAll(terrain.collectFinished());
        }
        return areas;
    }

    /**
     * Paints a tile.
     *
     * @param x the column
     * @param y the row
     * @param zoom the zoom level
     * @return its picture
     */
    private BufferedImage tile(int x, int y, ZoomLevel zoom) {
        int size = zoom.tileSize();
        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.translate(-x * size, -y * size);
            terrain.paint(graphics, new Rectangle(x * size, y * size, size, size), zoom);
        } finally {
            graphics.dispose();
        }
        return image;
    }

    /**
     * Returns whether a picture has only one color.
     *
     * @param image the picture
     * @return whether all pixels are the same
     */
    private static boolean isPlain(BufferedImage image) {
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                if (image.getRGB(x, y) != image.getRGB(0, 0)) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Tests that the visible blocks come first, then the map from far away, then the margin. */
    @Test
    public void testDrawsTheMostUrgentBlocksFirst() {
        Rectangle visible = new Rectangle(384, 384, 384, 384);
        terrain.show(visible, new Rectangle(0, 0, 1152, 1152), ZoomLevel.CLOSE);
        assertTrue(terrain.isVisiblePartUnfinished());

        List<Rectangle> areas = drawAll();

        assertEquals(visible, areas.getFirst());
        // The map has 50 x 50 tiles: four blocks from far away, each 1536 pixels at this level.
        for (int i = 1; i <= 4; i++) {
            assertEquals(1536, areas.get(i).width);
        }
        assertEquals(1 + 4 + 8, areas.size());
        assertFalse(terrain.isVisiblePartUnfinished());
        assertEquals(4, terrain.pictureCount(ZoomLevel.FAR));
        assertEquals(9, terrain.pictureCount(ZoomLevel.CLOSE));
    }

    /** Tests that nothing is drawn for a game whose map nobody looks at. */
    @Test
    public void testDrawsNothingBeforeTheMapIsShown() {
        terrain.collectFinished();
        map.setKind(3, 3, TerrainKind.CITY);
        terrain.tilesChanged(new IntRectangle(3, 3, 1, 1));
        assertTrue(tasks.isEmpty());
    }

    /** Tests that a missing block is shown in plain colors, and then enlarged from far away. */
    @Test
    public void testShowsAPreview() {
        map.setKind(20, 20, TerrainKind.CITY);
        terrain.tilesChanged(new IntRectangle(20, 20, 1, 1));
        assertTrue(isPlain(tile(20, 20, ZoomLevel.CLOSE)));
        terrain.show(ONE_BLOCK, ONE_BLOCK, ZoomLevel.CLOSE);
        drawAll();

        assertEquals(1, terrain.pictureCount(ZoomLevel.CLOSE));
        BufferedImage preview = tile(20, 20, ZoomLevel.CLOSE);
        assertFalse(isPlain(preview));
        BufferedImage far = tile(20, 20, ZoomLevel.FAR);
        assertEquals(far.getRGB(3, 5), preview.getRGB(3 * 4, 5 * 4));
    }

    /** Tests that only the blocks near a change are drawn again, and nothing if nothing visible changed. */
    @Test
    public void testDrawsOnlyChangedBlocksAgain() {
        Rectangle area = new Rectangle(0, 0, 1536, 1536);
        terrain.show(area, area, ZoomLevel.CLOSE);
        drawAll();

        terrain.tilesChanged(new IntRectangle(0, 0, 50, 50));
        assertTrue(tasks.isEmpty());

        // in the middle of the second block
        map.setTrack(12, 12, 4);
        terrain.tilesChanged(new IntRectangle(12, 12, 1, 1));
        assertEquals(List.of(new Rectangle(384, 384, 384, 384)), drawAll());

        // the terrain can be seen from four blocks if it changes next to their common corner
        map.setKind(16, 16, TerrainKind.MOUNTAIN);
        terrain.tilesChanged(new IntRectangle(16, 16, 1, 1));
        assertEquals(4, drawAll().size());
    }

    /** Tests that the old picture is shown until a changed block is drawn, and then the new one. */
    @Test
    public void testShowsTheOldPictureUntilTheNewOneIsThere() {
        terrain.show(ONE_BLOCK, ONE_BLOCK, ZoomLevel.CLOSE);
        drawAll();
        BufferedImage before = tile(3, 3, ZoomLevel.CLOSE);

        map.setKind(3, 3, TerrainKind.CITY);
        terrain.tilesChanged(new IntRectangle(3, 3, 1, 1));
        assertTrue(terrain.isVisiblePartUnfinished());
        assertEquals(before.getRGB(24, 24), tile(3, 3, ZoomLevel.CLOSE).getRGB(24, 24));

        drawAll();
        BufferedImage after = tile(3, 3, ZoomLevel.CLOSE);
        int same = 0;
        for (int i = 0; i < 48; i++) {
            same += before.getRGB(i, i) == after.getRGB(i, i) ? 1 : 0;
        }
        assertTrue(same < 10, "" + same);
    }

    /** Tests that a picture is thrown away if its tiles changed while it was drawn. */
    @Test
    public void testDropsOutdatedPictures() {
        terrain.show(ONE_BLOCK, ONE_BLOCK, ZoomLevel.CLOSE);
        tasks.poll().run();
        map.setKind(3, 3, TerrainKind.CITY);
        terrain.tilesChanged(new IntRectangle(3, 3, 1, 1));

        assertTrue(terrain.collectFinished().isEmpty());
        assertEquals(0, terrain.pictureCount(ZoomLevel.CLOSE));

        drawAll();
        assertEquals(1, terrain.pictureCount(ZoomLevel.CLOSE));
        assertFalse(terrain.isVisiblePartUnfinished());
    }

    /** Tests that another look draws everything again and ignores what was in work. */
    @Test
    public void testChangesTheStyle() {
        terrain.show(ONE_BLOCK, ONE_BLOCK, ZoomLevel.CLOSE);
        Runnable natural = tasks.poll();
        tasks.clear();
        terrain.setStyle(TerrainStyle.VINTAGE);
        natural.run();
        assertEquals(List.of(new Rectangle(0, 0, 2400, 2400)), terrain.collectFinished(),
                "the whole map looks different");
        assertTrue(terrain.collectFinished().isEmpty());

        terrain.setStyle(TerrainStyle.VINTAGE);
        assertTrue(terrain.collectFinished().isEmpty(), "the same look changes nothing");

        drawAll();
        assertEquals(1, terrain.pictureCount(ZoomLevel.CLOSE));
        assertEquals(4, terrain.pictureCount(ZoomLevel.FAR));
        // vintage paper is much more red than green land
        int color = tile(3, 3, ZoomLevel.CLOSE).getRGB(24, 24);
        assertTrue((color >> 16 & 255) > (color >> 8 & 255));
    }

    /**
     * Tests that the threads have the normal priority, also if a thread with a low one creates them.
     * With a low priority the whole game stands still while other programs use all processors.
     *
     * @throws Exception if the thread fails
     */
    @Test
    public void testThreadsHaveNormalPriority() throws Exception {
        int before = Thread.currentThread().getPriority();
        Thread.currentThread().setPriority(Thread.MIN_PRIORITY);
        ExecutorService threads = TerrainBlocks.newThreads();
        try {
            assertEquals(Thread.NORM_PRIORITY, (int) threads.submit(() -> Thread.currentThread().getPriority()).get());
        } finally {
            Thread.currentThread().setPriority(before);
            threads.shutdownNow();
        }
    }

    /** Tests that a closed terrain draws nothing more. */
    @Test
    public void testCloseStopsTheDrawing() {
        terrain.show(ONE_BLOCK, ONE_BLOCK, ZoomLevel.CLOSE);
        terrain.close();
        List<Runnable> started = new ArrayList<>(tasks);
        tasks.clear();
        started.getFirst().run();

        assertTrue(terrain.collectFinished().isEmpty());
        terrain.show(ONE_BLOCK, new Rectangle(0, 0, 1000, 1000), ZoomLevel.CLOSE);
        assertTrue(tasks.isEmpty());
    }

    /** Tests that the blocks used longest ago are dropped when the player has seen much of the map. */
    @Test
    public void testKeepsALimitedNumberOfPictures() {
        TerrainBlocks small = new TerrainBlocks(map.world, TerrainStyle.NATURAL, Runnable::run, 3);
        for (int column = 0; column < 5; column++) {
            Rectangle area = new Rectangle(column * 384, 0, 384, 384);
            small.show(area, area, ZoomLevel.CLOSE);
            while (small.isVisiblePartUnfinished()) {
                small.collectFinished();
            }
        }
        small.collectFinished();
        assertEquals(3, small.pictureCount(ZoomLevel.CLOSE));
        assertEquals(4, small.pictureCount(ZoomLevel.FAR));

        // More are kept if they are needed at the same time.
        Rectangle wide = new Rectangle(0, 0, 5 * 384, 384);
        small.show(wide, wide, ZoomLevel.CLOSE);
        while (small.isVisiblePartUnfinished()) {
            small.collectFinished();
        }
        small.collectFinished();
        assertEquals(5, small.pictureCount(ZoomLevel.CLOSE));
    }
}
