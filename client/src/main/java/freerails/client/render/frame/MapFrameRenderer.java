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
import freerails.model.world.UnmodifiableWorld;
import freerails.model.world.WorldMapListener;
import freerails.util.geometry.IntPoint2D;
import freerails.util.geometry.IntRectangle;
import freerails.client.render.map.MapOverlay;
import freerails.client.render.map.MapRenderer;

import java.util.function.Function;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Renders frames of the detailed and the overview map on the game thread. The user interface
 * thread asks for a frame with {@link #request}; the next tick of the game loop renders the newest
 * request with {@link #renderPending()}, and a newer request replaces one that waits. It
 * keeps the background of a larger area than is visible, so scrolling a little does not render the
 * background again unless the zoom level changes, and renders the overview map only
 * when tiles changed.
 * <p>
 * As a {@link WorldMapListener} it hears of changed tiles on the game thread. Apart from
 * {@link #request}, it is confined to the game thread.
 */
public final class MapFrameRenderer implements WorldMapListener, AutoCloseable {

    /** The least margin of the background around the visible part, in pixels at the closest zoom level. */
    private static final int BACKGROUND_OVERSCAN = 768;

    private final UnmodifiableWorld world;
    private final Function<MapFrameRequest, MapOverlay> overlays;
    private final DetailMapRenderer mainRenderer;
    private final MapRenderer overviewRenderer;
    private final AtomicReference<PendingFrame> pending = new AtomicReference<>();
    private boolean backgroundDirty = true;
    private boolean overviewDirty = true;
    private Rectangle cachedBackgroundBounds;
    private ZoomLevel cachedBackgroundZoom;

    /**
     * Creates the renderer.
     *
     * @param world the world whose changed tiles are drawn
     * @param overlays takes what is drawn on top of the world in a frame, on the game thread
     * @param mainRenderer the renderer of the detailed map
     * @param overviewRenderer the renderer of the overview map
     */
    public MapFrameRenderer(UnmodifiableWorld world, Function<MapFrameRequest, MapOverlay> overlays,
                            DetailMapRenderer mainRenderer, MapRenderer overviewRenderer) {
        this.world = Objects.requireNonNull(world, "world");
        this.overlays = Objects.requireNonNull(overlays, "overlays");
        this.mainRenderer = Objects.requireNonNull(mainRenderer, "mainRenderer");
        this.overviewRenderer = Objects.requireNonNull(overviewRenderer, "overviewRenderer");
    }

    /**
     * Returns the size of a tile on the overview map.
     *
     * @return the size in pixels
     */
    public double overviewScale() {
        return overviewRenderer.scale();
    }

    /**
     * Asks for a frame. A request that is still waiting is dropped: its future is cancelled. May
     * be called from any thread.
     *
     * @param request what the frame shows
     * @return the frame, completed on the game thread; fails if rendering throws
     */
    public CompletableFuture<RenderedFrame> request(MapFrameRequest request) {
        PendingFrame frame = new PendingFrame(Objects.requireNonNull(request, "request"), new CompletableFuture<>());
        PendingFrame older = pending.getAndSet(frame);
        if (older != null) {
            older.result().cancel(false);
        }
        return frame.result();
    }

    /**
     * Renders the newest requested frame, if there is one. A tick participant of the game loop.
     */
    public void renderPending() {
        PendingFrame frame = pending.getAndSet(null);
        if (frame == null) {
            return;
        }
        try {
            frame.result().complete(renderFrame(frame.request()));
        } catch (RuntimeException exception) {
            frame.result().completeExceptionally(exception);
        }
    }

    /**
     * Refreshes the changed tiles of both maps.
     *
     * @param changedTiles the changed tiles
     */
    @Override
    public void tilesChanged(IntRectangle changedTiles) {
        long tileCount = (long) changedTiles.width() * changedTiles.height();
        if (tileCount > 100) {
            mainRenderer.refreshAll();
            overviewRenderer.refreshAll();
        } else {
            IntPoint2D mapSize = world.getMapSize();
            IntRectangle clipped = changedTiles.intersection(new IntRectangle(0, 0, mapSize.x(), mapSize.y()));
            for (int x = clipped.x(); x < clipped.x() + clipped.width(); x++) {
                for (int y = clipped.y(); y < clipped.y() + clipped.height(); y++) {
                    IntPoint2D tile = new IntPoint2D(x, y);
                    mainRenderer.refreshTile(tile);
                    overviewRenderer.refreshTile(tile);
                }
            }
        }
        backgroundDirty = true;
        overviewDirty = true;
    }

    /**
     * Drops the frame that waits, if any: its future is cancelled.
     */
    @Override
    public void close() {
        PendingFrame frame = pending.getAndSet(null);
        if (frame != null) {
            frame.result().cancel(false);
        }
    }

    /**
     * Renders a frame.
     *
     * @param request what the frame shows
     * @return the frame
     */
    private RenderedFrame renderFrame(MapFrameRequest request) {
        ZoomLevel zoom = request.zoom();
        int mapWidth = world.getMapSize().x() * zoom.tileSize();
        int mapHeight = world.getMapSize().y() * zoom.tileSize();
        IntRectangle area = request.visibleArea();
        int x = area.x();
        int y = area.y();
        int width = area.width();
        int height = area.height();
        Rectangle visible = new Rectangle(x, y, width, height);

        int backgroundX = 0;
        int backgroundY = 0;
        int backgroundWidth = 0;
        int backgroundHeight = 0;
        int[] backgroundPixels = null;
        boolean rebuildBackground = backgroundDirty || zoom != cachedBackgroundZoom
                || !cachedBackgroundBounds.contains(visible);
        backgroundDirty = false;
        if (rebuildBackground) {
            // From farther away the same margin has more tiles, which take longer to paint.
            int divisor = ZoomLevel.CLOSE.tileSize() / zoom.tileSize();
            int marginX = Math.max(BACKGROUND_OVERSCAN, width / 2) / divisor;
            int marginY = Math.max(BACKGROUND_OVERSCAN, height / 2) / divisor;
            backgroundX = Math.max(0, x - marginX);
            backgroundY = Math.max(0, y - marginY);
            int right = Math.min(mapWidth, x + width + marginX);
            int bottom = Math.min(mapHeight, y + height + marginY);
            backgroundWidth = Math.max(1, right - backgroundX);
            backgroundHeight = Math.max(1, bottom - backgroundY);
            Rectangle backgroundBounds = new Rectangle(backgroundX, backgroundY, backgroundWidth, backgroundHeight);
            BufferedImage background = new BufferedImage(backgroundWidth, backgroundHeight, BufferedImage.TYPE_INT_ARGB);
            Graphics2D backgroundGraphics = background.createGraphics();
            try {
                backgroundGraphics.translate(-backgroundX, -backgroundY);
                mainRenderer.paintBackgroundRect(backgroundGraphics, backgroundBounds, zoom);
            } finally {
                backgroundGraphics.dispose();
            }
            backgroundPixels = background.getRGB(0, 0, backgroundWidth, backgroundHeight, null, 0, backgroundWidth);
            cachedBackgroundBounds = backgroundBounds;
            cachedBackgroundZoom = zoom;
        }

        BufferedImage dynamicImage = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = dynamicImage.createGraphics();
        try {
            graphics.translate(-x, -y);
            mainRenderer.paintDynamicRect(graphics, visible, overlays.apply(request), zoom);
        } finally {
            graphics.dispose();
        }

        IntPoint2D overviewSize = overviewRenderer.getMapSizeInPixels();
        int overviewWidth = Math.max(1, overviewSize.x());
        int overviewHeight = Math.max(1, overviewSize.y());
        int[] overviewPixels = null;
        if (overviewDirty) {
            overviewDirty = false;
            BufferedImage overview = new BufferedImage(overviewWidth, overviewHeight, BufferedImage.TYPE_INT_ARGB);
            Graphics2D overviewGraphics = overview.createGraphics();
            try {
                overviewRenderer.paintBackgroundRect(overviewGraphics, new Rectangle(0, 0, overviewWidth, overviewHeight));
            } finally {
                overviewGraphics.dispose();
            }
            overviewPixels = overview.getRGB(0, 0, overviewWidth, overviewHeight, null, 0, overviewWidth);
        }

        double scaleX = overviewWidth / (double) mapWidth;
        double scaleY = overviewHeight / (double) mapHeight;
        return new RenderedFrame(
                zoom, x, y, width, height,
                backgroundX, backgroundY, backgroundWidth, backgroundHeight, backgroundPixels,
                dynamicImage.getRGB(0, 0, width, height, null, 0, width),
                overviewWidth, overviewHeight, overviewPixels,
                x * scaleX, y * scaleY, visible.getWidth() * scaleX, visible.getHeight() * scaleY);
    }

    /**
     * A requested frame and the future of its result.
     *
     * @param request what the frame shows
     * @param result completes with the frame
     */
    private record PendingFrame(MapFrameRequest request, CompletableFuture<RenderedFrame> result) {}
}
