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

package freerails.client.render.frame;

import freerails.client.render.asset.ZoomLevel;
import freerails.client.render.map.detail.DetailMapRenderer;
import freerails.client.render.map.overview.OverviewMapRenderer;
import freerails.client.render.terrain.TerrainBlocks;
import freerails.client.render.terrain.TerrainStyle;
import freerails.model.MapFixtureFactory2;
import freerails.model.world.World;
import freerails.util.geometry.IntPoint2D;
import freerails.util.geometry.IntRectangle;
import freerails.client.render.TileSetGraphicsAssets;
import freerails.client.render.map.MapOverlay;
import freerails.client.service.construction.BuildMode;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests the map frame renderer: the newest request wins, the background and the overview are
 * rendered again only when needed, and a closed renderer drops its waiting frame.
 */
public class MapFrameRendererTest {

    private MapFrameRenderer renderer;
    /** The terrain blocks to draw. */
    private final Deque<Runnable> tasks = new ArrayDeque<>();
    /** The width of the map in pixels at the closest zoom level. */
    private int mapWidth;

    /**
     * Creates the renderer of a fixture world.
     *
     * @throws Exception if the graphics cannot be loaded
     */
    @BeforeEach
    protected void setUp() throws Exception {

        World world = MapFixtureFactory2.getCopy();
        mapWidth = world.getMapSize().x() * ZoomLevel.CLOSE.tileSize();
        TileSetGraphicsAssets assets = new TileSetGraphicsAssets(world);
        renderer = new MapFrameRenderer(world,
                request -> new MapOverlay(request.cursor(), request.cursorMessage(), BuildMode.BUILD_TRACK, Map.of(),
                        null, null, request.showCargoAtStations(), request.showStationBorders(), null, null, 0),
                new DetailMapRenderer(world, assets, new TerrainBlocks(world, TerrainStyle.NATURAL, tasks::add),
                        world.getPlayer(0)),
                OverviewMapRenderer.create(world, new IntPoint2D(200, 200), assets.getTerrainColors()));
    }

    /**
     * Lets go of the images, because all tests stay in memory until the last one has run.
     *
     * @throws Exception never
     */
    @AfterEach
    protected void tearDown() throws Exception {
        renderer = null;
        tasks.clear();

    }

    /**
     * Returns a request for the top left corner of the map.
     *
     * @param width the width of the viewport
     * @return the request
     */
    private static MapFrameRequest request(double width) {
        return request(width, ZoomLevel.CLOSE);
    }

    /**
     * Returns a request for the top left corner of the map.
     *
     * @param width the width of the viewport
     * @param zoom the zoom level
     * @return the request
     */
    private static MapFrameRequest request(double width, ZoomLevel zoom) {
        return request(new IntRectangle(0, 0, (int) width, 100), zoom);
    }

    /**
     * Returns a request for a part of the map.
     *
     * @param area the visible part
     * @param zoom the zoom level
     * @return the request
     */
    private static MapFrameRequest request(IntRectangle area, ZoomLevel zoom) {
        return new MapFrameRequest(zoom, area, new IntPoint2D(1, 1), null, false, false);
    }

    /**
     * Renders a part of the map at the closest zoom level.
     *
     * @param area the visible part
     * @return the frame
     */
    private RenderedFrame render(IntRectangle area) {
        CompletableFuture<RenderedFrame> frame = renderer.request(request(area, ZoomLevel.CLOSE));
        renderer.renderPending();
        return frame.join();
    }

    /** Tests that nothing is rendered without a request. */
    @Test
    public void testRendersNothingWithoutRequest() {
        renderer.renderPending();
    }

    /** Tests that a request is rendered on the next tick. */
    @Test
    public void testRendersTheRequest() {
        CompletableFuture<RenderedFrame> frame = renderer.request(request(200));
        assertFalse(frame.isDone());

        renderer.renderPending();

        RenderedFrame rendered = frame.join();
        // The margin of 128 pixels ends at the edges of the map.
        assertEquals(0, rendered.x());
        assertEquals(0, rendered.y());
        assertEquals(328, rendered.width());
        assertEquals(228, rendered.height());
        assertEquals(328 * 228, rendered.dynamicPixels().length);
        assertNotNull(rendered.backgroundPixels());
        assertNotNull(rendered.overviewPixels());
    }

    /** Tests that the time of each frame is measured, apart for frames with a new background. */
    @Test
    public void testMeasuresFrames() {
        assertEquals(FrameLoad.NONE, renderer.load());
        render(new IntRectangle(0, 0, 200, 100));
        render(new IntRectangle(0, 0, 200, 100));
        render(new IntRectangle(0, 0, 200, 100));

        assertEquals(1, renderer.load().withBackground().count());
        assertEquals(2, renderer.load().withoutBackground().count());
        assertEquals(3, renderer.load().all().count());
        assertTrue(renderer.load().all().average() > 0);
    }

    /** Tests that a newer request replaces one that waits. */
    @Test
    public void testNewestRequestWins() {
        CompletableFuture<RenderedFrame> older = renderer.request(request(200));
        CompletableFuture<RenderedFrame> newer = renderer.request(request(300));

        renderer.renderPending();

        assertTrue(older.isCancelled());
        assertEquals(428, newer.join().width());
    }

    /** Tests that what moves has a margin on each side, but the visible part on the overview has none. */
    @Test
    public void testRendersAMargin() {
        RenderedFrame frame = render(new IntRectangle(1000, 900, 200, 100));

        assertEquals(1000 - 128, frame.x());
        assertEquals(900 - 128, frame.y());
        assertEquals(200 + 2 * 128, frame.width());
        assertEquals(100 + 2 * 128, frame.height());
        double scale = renderer.overviewScale() / ZoomLevel.CLOSE.tileSize();
        assertEquals(1000 * scale, frame.viewportX(), 0.5);
        assertEquals(200 * scale, frame.viewportWidth(), 0.5);
    }

    /** Tests that the background is rendered again before the view reaches its edge. */
    @Test
    public void testRendersTheNextBackgroundEarly() {
        render(new IntRectangle(0, 0, 200, 100));

        // The background ends 768 pixels beyond the visible part.
        assertNull(render(new IntRectangle(384, 0, 200, 100)).backgroundPixels());
        RenderedFrame next = render(new IntRectangle(385, 0, 200, 100));
        assertNotNull(next.backgroundPixels());
        assertEquals(0, next.backgroundX());
        assertEquals(385 + 200 + 768, next.backgroundWidth());
    }

    /** Tests that the edge of the map does not count as the edge of the background. */
    @Test
    public void testKeepsBackgroundAtTheEdgeOfTheMap() {
        int right = mapWidth - 200;
        render(new IntRectangle(right - 300, 0, 200, 100));

        assertNull(render(new IntRectangle(right, 0, 200, 100)).backgroundPixels());
        assertNull(render(new IntRectangle(right, 0, 200, 100)).backgroundPixels());
    }

    /** Tests that the background and the overview are kept until tiles change. */
    @Test
    public void testKeepsBackgroundUntilTilesChange() {
        CompletableFuture<RenderedFrame> first = renderer.request(request(200));
        renderer.renderPending();
        assertNotNull(first.join().backgroundPixels());

        CompletableFuture<RenderedFrame> second = renderer.request(request(200));
        renderer.renderPending();
        assertNull(second.join().backgroundPixels());
        assertNull(second.join().overviewPixels());

        renderer.tilesChanged(new IntRectangle(2, 2, 1, 1));
        CompletableFuture<RenderedFrame> third = renderer.request(request(200));
        renderer.renderPending();
        assertNotNull(third.join().backgroundPixels());
        assertNotNull(third.join().overviewPixels());
    }

    /** Tests that a new zoom level renders the background again, but not the overview. */
    @Test
    public void testZoomLevelRendersTheBackgroundAgain() {
        renderer.request(request(200));
        renderer.renderPending();

        for (ZoomLevel zoom : new ZoomLevel[]{ZoomLevel.FAR, ZoomLevel.CLOSE}) {
            CompletableFuture<RenderedFrame> frame = renderer.request(request(200, zoom));
            renderer.renderPending();

            assertEquals(zoom, frame.join().zoom());
            assertNotNull(frame.join().backgroundPixels());
            assertNull(frame.join().overviewPixels());
        }
    }

    /** Tests that terrain drawn in the background is shown when the visible part is complete. */
    @Test
    public void testShowsFinishedTerrain() {
        render(new IntRectangle(0, 0, 200, 100));
        assertNull(render(new IntRectangle(0, 0, 200, 100)).backgroundPixels());

        // The first task is the only visible block.
        tasks.poll().run();
        assertNotNull(render(new IntRectangle(0, 0, 200, 100)).backgroundPixels());
        assertNull(render(new IntRectangle(0, 0, 200, 100)).backgroundPixels());
    }

    /** Tests that closing drops the frame that waits. */
    @Test
    public void testCloseDropsTheWaitingFrame() {
        CompletableFuture<RenderedFrame> frame = renderer.request(request(200));

        renderer.close();
        renderer.renderPending();

        assertTrue(frame.isCancelled());
    }
}
