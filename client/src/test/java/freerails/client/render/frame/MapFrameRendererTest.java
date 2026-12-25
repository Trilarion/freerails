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
import freerails.model.MapFixtureFactory2;
import freerails.model.world.World;
import freerails.util.geometry.IntPoint2D;
import freerails.util.geometry.IntRectangle;
import freerails.client.render.TileSetGraphicsAssets;
import freerails.client.render.map.MapOverlay;
import freerails.client.service.construction.BuildMode;

import java.util.Map;
import junit.framework.TestCase;
import java.util.concurrent.CompletableFuture;

/**
 * Tests the map frame renderer: the newest request wins, the background and the overview are
 * rendered again only when needed, and a closed renderer drops its waiting frame.
 */
public class MapFrameRendererTest extends TestCase {

    private MapFrameRenderer renderer;

    /**
     * Creates the renderer of a fixture world.
     *
     * @throws Exception if the graphics cannot be loaded
     */
    @Override
    protected void setUp() throws Exception {
        super.setUp();
        World world = MapFixtureFactory2.getCopy();
        TileSetGraphicsAssets assets = new TileSetGraphicsAssets(world);
        renderer = new MapFrameRenderer(world,
                request -> new MapOverlay(request.cursor(), request.cursorMessage(), BuildMode.BUILD_TRACK, Map.of(),
                        null, null, request.showCargoAtStations(), request.showStationBorders(), null, null, 0),
                new DetailMapRenderer(world, assets, world.getPlayer(0)),
                OverviewMapRenderer.create(world, new IntPoint2D(200, 200), assets.getTerrainColors()));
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
        return new MapFrameRequest(zoom, new IntRectangle(0, 0, (int) width, 100), new IntPoint2D(1, 1), null, false, false);
    }

    /** Tests that nothing is rendered without a request. */
    public void testRendersNothingWithoutRequest() {
        renderer.renderPending();
    }

    /** Tests that a request is rendered on the next tick. */
    public void testRendersTheRequest() {
        CompletableFuture<RenderedFrame> frame = renderer.request(request(200));
        assertFalse(frame.isDone());

        renderer.renderPending();

        RenderedFrame rendered = frame.join();
        assertEquals(200, rendered.width());
        assertEquals(100, rendered.height());
        assertEquals(200 * 100, rendered.dynamicPixels().length);
        assertNotNull(rendered.backgroundPixels());
        assertNotNull(rendered.overviewPixels());
    }

    /** Tests that a newer request replaces one that waits. */
    public void testNewestRequestWins() {
        CompletableFuture<RenderedFrame> older = renderer.request(request(200));
        CompletableFuture<RenderedFrame> newer = renderer.request(request(300));

        renderer.renderPending();

        assertTrue(older.isCancelled());
        assertEquals(300, newer.join().width());
    }

    /** Tests that the background and the overview are kept until tiles change. */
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

    /** Tests that closing drops the frame that waits. */
    public void testCloseDropsTheWaitingFrame() {
        CompletableFuture<RenderedFrame> frame = renderer.request(request(200));

        renderer.close();
        renderer.renderPending();

        assertTrue(frame.isCancelled());
    }
}
