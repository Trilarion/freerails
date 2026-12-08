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

package freerails.client.render.map;

import freerails.client.render.asset.TileSetGraphicsAssets;
import freerails.client.render.map.detail.DetailMapRenderer;
import freerails.client.render.map.overview.OverviewMapRenderer;
import freerails.client.service.construction.ConstructionService;
import freerails.client.service.notification.GameMessages;
import freerails.client.session.TestGameSessions;
import freerails.client.session.TestGameSessions.LocalGameSession;
import freerails.model.MapFixtureFactory2;
import freerails.model.world.World;
import freerails.util.geometry.IntPoint2D;
import freerails.util.geometry.IntRectangle;
import junit.framework.TestCase;

import java.awt.Dimension;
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
        LocalGameSession session = TestGameSessions.create(world, world.getPlayer(0));
        TileSetGraphicsAssets assets = new TileSetGraphicsAssets(world);
        ConstructionService construction = ConstructionService.create(session, Runnable::run, message -> {},
                change -> {});
        renderer = new MapFrameRenderer(session, () -> 0, construction, new GameMessages(),
                new DetailMapRenderer(world, assets, session.getPlayer()),
                OverviewMapRenderer.create(world, new Dimension(200, 200), assets.getTerrainColors()));
    }

    /**
     * Returns a request for the top left corner of the map.
     *
     * @param width the width of the viewport
     * @return the request
     */
    private static MapFrameRequest request(double width) {
        return new MapFrameRequest(width, 100, 0, 0, new IntPoint2D(1, 1), null, false, false);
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

    /** Tests that closing drops the frame that waits. */
    public void testCloseDropsTheWaitingFrame() {
        CompletableFuture<RenderedFrame> frame = renderer.request(request(200));

        renderer.close();
        renderer.renderPending();

        assertTrue(frame.isCancelled());
    }
}
