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
import freerails.util.concurrent.TimingWindow;
import freerails.util.geometry.IntPoint2D;
import freerails.util.geometry.IntRectangle;
import freerails.client.render.map.MapOverlay;
import freerails.client.render.map.MapRenderer;

import java.time.Duration;
import java.util.function.Function;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Renders frames of the detailed and the overview map on the game thread. The user interface
 * thread asks for a frame with {@link #request}; the next tick of the game loop renders the newest
 * request with {@link #renderPending()}, and a newer request replaces one that waits. A frame
 * covers more than the visible part, because the map scrolls on until the next frame is
 * shown. The background has a large margin and is rendered again when half of it is used up, when tiles
 * changed, or when the zoom level changes; what moves has a small margin and is rendered in
 * every frame. The overview map is rendered only when tiles changed.
 * <p>
 * As a {@link WorldMapListener} it hears of changed tiles on the game thread. Apart from
 * {@link #request}, it is confined to the game thread.
 */
public final class MapFrameRenderer implements WorldMapListener, AutoCloseable {

    /** The least margin of the background around the visible part, in pixels at the closest zoom level. */
    private static final int BACKGROUND_OVERSCAN = 768;
    /** The margin of what moves around the visible part, in pixels: more than the map scrolls between two frames. */
    private static final int DYNAMIC_OVERSCAN = 128;
    /** How often the background is rendered again at most while terrain is being drawn, in nanoseconds. */
    private static final long TERRAIN_NANOS = 200_000_000;
    private static final Duration LOAD_WINDOW = Duration.ofSeconds(5);

    private final UnmodifiableWorld world;
    private final Function<MapFrameRequest, MapOverlay> overlays;
    private final DetailMapRenderer mainRenderer;
    private final MapRenderer overviewRenderer;
    private final AtomicReference<PendingFrame> pending = new AtomicReference<>();
    private final TimingWindow withBackground = new TimingWindow(LOAD_WINDOW);
    private final TimingWindow withoutBackground = new TimingWindow(LOAD_WINDOW);
    private boolean backgroundDirty = true;
    /** Whether terrain was finished that no frame shows yet. */
    private boolean terrainArrived;
    /** Whether the last background lacked terrain in the visible part. */
    private boolean terrainMissing;
    private long backgroundTime;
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
     * Takes over the terrain drawn in the background, and renders the newest requested frame, if
     * there is one. A tick participant of the game loop.
     */
    public void renderPending() {
        terrainArrived |= mainRenderer.collectTerrain();
        PendingFrame frame = pending.getAndSet(null);
        if (frame == null) {
            return;
        }
        try {
            long start = System.nanoTime();
            RenderedFrame rendered = renderFrame(frame.request());
            long end = System.nanoTime();
            (rendered.backgroundPixels() != null ? withBackground : withoutBackground).add((end - start) / 1e6, end);
            frame.result().complete(rendered);
        } catch (RuntimeException exception) {
            frame.result().completeExceptionally(exception);
        }
    }

    /**
     * Returns how long rendering took in the last seconds. Called on the game thread.
     *
     * @return the load
     */
    public FrameLoad load() {
        long now = System.nanoTime();
        return new FrameLoad(withBackground.summary(now), withoutBackground.summary(now));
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
            mainRenderer.terrainChanged(changedTiles);
            mainRenderer.refreshAll();
            overviewRenderer.refreshAll();
        } else {
            IntPoint2D mapSize = world.getMapSize();
            IntRectangle clipped = changedTiles.intersection(new IntRectangle(0, 0, mapSize.x(), mapSize.y()));
            mainRenderer.terrainChanged(clipped);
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
     * Drops the frame that waits, if any: its future is cancelled. Stops the drawing of the terrain.
     */
    @Override
    public void close() {
        PendingFrame frame = pending.getAndSet(null);
        if (frame != null) {
            frame.result().cancel(false);
        }
        mainRenderer.close();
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
        Rectangle map = new Rectangle(0, 0, mapWidth, mapHeight);
        Rectangle visible = new Rectangle(area.x(), area.y(), area.width(), area.height());
        // From farther away the same margin has more tiles, which take longer to paint.
        int divisor = ZoomLevel.CLOSE.tileSize() / zoom.tileSize();
        int marginX = Math.max(BACKGROUND_OVERSCAN, visible.width / 2) / divisor;
        int marginY = Math.max(BACKGROUND_OVERSCAN, visible.height / 2) / divisor;

        int backgroundX = 0;
        int backgroundY = 0;
        int backgroundWidth = 0;
        int backgroundHeight = 0;
        int[] backgroundPixels = null;
        // Finished terrain is shown at once if it completes the visible part, or else a few times per second.
        boolean showTerrain = terrainArrived && (terrainMissing && !mainRenderer.isTerrainUnfinished()
                || System.nanoTime() - backgroundTime > TERRAIN_NANOS);
        boolean rebuildBackground = backgroundDirty || showTerrain || zoom != cachedBackgroundZoom
                || !cachedBackgroundBounds.contains(grown(visible, marginX / 2, marginY / 2, map));
        backgroundDirty = false;
        if (rebuildBackground) {
            Rectangle backgroundBounds = grown(visible, marginX, marginY, map);
            mainRenderer.prepareTerrain(visible, backgroundBounds, zoom);
            backgroundX = backgroundBounds.x;
            backgroundY = backgroundBounds.y;
            backgroundWidth = backgroundBounds.width;
            backgroundHeight = backgroundBounds.height;
            BufferedImage background = new BufferedImage(backgroundWidth, backgroundHeight, BufferedImage.TYPE_INT_ARGB_PRE);
            Graphics2D backgroundGraphics = background.createGraphics();
            try {
                backgroundGraphics.translate(-backgroundX, -backgroundY);
                mainRenderer.paintBackgroundRect(backgroundGraphics, backgroundBounds, zoom);
            } finally {
                backgroundGraphics.dispose();
            }
            backgroundPixels = pixels(background);
            cachedBackgroundBounds = backgroundBounds;
            cachedBackgroundZoom = zoom;
            terrainArrived = false;
            terrainMissing = mainRenderer.isTerrainUnfinished();
            backgroundTime = System.nanoTime();
        } else {
            mainRenderer.prepareTerrain(visible, cachedBackgroundBounds, zoom);
        }

        MapOverlay overlay = overlays.apply(request);
        Rectangle dynamic = grown(visible, DYNAMIC_OVERSCAN, DYNAMIC_OVERSCAN, map);
        BufferedImage dynamicImage = new BufferedImage(dynamic.width, dynamic.height, BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D graphics = dynamicImage.createGraphics();
        try {
            graphics.translate(-dynamic.x, -dynamic.y);
            mainRenderer.paintDynamicRect(graphics, dynamic, overlay, zoom);
        } finally {
            graphics.dispose();
        }

        IntPoint2D overviewSize = overviewRenderer.getMapSizeInPixels();
        int overviewWidth = Math.max(1, overviewSize.x());
        int overviewHeight = Math.max(1, overviewSize.y());
        int[] overviewPixels = null;
        if (overviewDirty) {
            overviewDirty = false;
            BufferedImage overview = new BufferedImage(overviewWidth, overviewHeight, BufferedImage.TYPE_INT_ARGB_PRE);
            Graphics2D overviewGraphics = overview.createGraphics();
            try {
                overviewRenderer.paintBackgroundRect(overviewGraphics, new Rectangle(0, 0, overviewWidth, overviewHeight));
            } finally {
                overviewGraphics.dispose();
            }
            overviewPixels = pixels(overview);
        }

        double scaleX = overviewWidth / (double) mapWidth;
        double scaleY = overviewHeight / (double) mapHeight;
        return new RenderedFrame(
                zoom, dynamic.x, dynamic.y, dynamic.width, dynamic.height,
                backgroundX, backgroundY, backgroundWidth, backgroundHeight, backgroundPixels,
                pixels(dynamicImage),
                overviewWidth, overviewHeight, overviewPixels,
                visible.x * scaleX, visible.y * scaleY, visible.getWidth() * scaleX, visible.getHeight() * scaleY,
                overlay.quickMessage(), overlay.permanentMessage());
    }

    /**
     * Returns the pixels of an image without copying them. The image must not be drawn on afterwards.
     *
     * @param image an image with one integer per pixel
     * @return the pixels, row by row
     */
    private static int[] pixels(BufferedImage image) {
        return ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
    }

    /**
     * Returns an area with a margin on each side, as far as the map goes.
     *
     * @param area the area
     * @param marginX the margin on the left and on the right
     * @param marginY the margin at the top and at the bottom
     * @param map the area of the map
     * @return the larger area
     */
    private static Rectangle grown(Rectangle area, int marginX, int marginY, Rectangle map) {
        Rectangle grown = new Rectangle(area);
        grown.grow(marginX, marginY);
        return grown.intersection(map);
    }

    /**
     * A requested frame and the future of its result.
     *
     * @param request what the frame shows
     * @param result completes with the frame
     */
    private record PendingFrame(MapFrameRequest request, CompletableFuture<RenderedFrame> result) {}
}
