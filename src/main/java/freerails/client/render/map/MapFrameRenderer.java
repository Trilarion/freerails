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

import freerails.client.render.map.detail.DetailMapRenderer;
import freerails.client.service.construction.ConstructionService;
import freerails.client.service.notification.GameMessages;
import freerails.client.session.GameSession;
import freerails.model.world.UnmodifiableWorld;
import freerails.model.world.WorldMapListener;
import freerails.util.geometry.IntPoint2D;
import freerails.util.geometry.IntRectangle;

import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.LongSupplier;

/**
 * Renders frames of the detailed and the overview map on the game thread. The user interface
 * thread asks for a frame with {@link #request}; the next tick of the game loop renders the newest
 * request with {@link #renderPending()}, and a newer request replaces one that waits. It keeps the background of a larger area than is visible, so
 * scrolling a little does not render the background again, and renders the overview map only
 * when tiles changed.
 * <p>
 * As a {@link WorldMapListener} it hears of changed tiles on the game thread. Apart from
 * {@link #request}, it is confined to the game thread.
 */
public final class MapFrameRenderer implements WorldMapListener, AutoCloseable {

    private static final int BACKGROUND_OVERSCAN = 768;

    private final GameSession session;
    private final LongSupplier lastTickTime;
    private final ConstructionService construction;
    private final GameMessages messages;
    private final DetailMapRenderer mainRenderer;
    private final MapRenderer overviewRenderer;
    private final int mapWidth;
    private final int mapHeight;
    private final AtomicReference<PendingFrame> pending = new AtomicReference<>();
    private boolean backgroundDirty = true;
    private boolean overviewDirty = true;
    private Rectangle cachedBackgroundBounds;

    /**
     * Creates the renderer.
     *
     * @param session the session, whose world is drawn
     * @param lastTickTime the time of the last game tick in milliseconds, to move the trains smoothly
     * @param construction the construction services, whose planned track is drawn
     * @param messages the messages drawn on the map
     * @param mainRenderer the renderer of the detailed map
     * @param overviewRenderer the renderer of the overview map
     */
    public MapFrameRenderer(GameSession session, LongSupplier lastTickTime,
                            ConstructionService construction, GameMessages messages,
                            DetailMapRenderer mainRenderer, MapRenderer overviewRenderer) {
        this.session = Objects.requireNonNull(session, "session");
        this.lastTickTime = Objects.requireNonNull(lastTickTime, "lastTickTime");
        this.construction = Objects.requireNonNull(construction, "construction");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.mainRenderer = Objects.requireNonNull(mainRenderer, "mainRenderer");
        this.overviewRenderer = Objects.requireNonNull(overviewRenderer, "overviewRenderer");
        IntPoint2D size = mainRenderer.getMapSizeInPixels();
        mapWidth = size.x();
        mapHeight = size.y();
    }

    /**
     * Returns the size of the detailed map.
     *
     * @return the size in pixels
     */
    public IntPoint2D mapSizeInPixels() {
        return new IntPoint2D(mapWidth, mapHeight);
    }

    /**
     * Returns the size of a tile on the detailed map.
     *
     * @return the size in pixels
     */
    public double scale() {
        return mainRenderer.scale();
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
            IntPoint2D mapSize = session.getWorld().getMapSize();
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
        int width = Math.max(1, (int) Math.ceil(request.viewportWidth()));
        int height = Math.max(1, (int) Math.ceil(request.viewportHeight()));
        double maxX = Math.max(0, mapWidth - request.viewportWidth());
        double maxY = Math.max(0, mapHeight - request.viewportHeight());
        int x = (int) Math.round(request.horizontalValue() * maxX);
        int y = (int) Math.round(request.verticalValue() * maxY);
        x = Math.clamp(x, 0, Math.max(0, mapWidth - width));
        y = Math.clamp(y, 0, Math.max(0, mapHeight - height));
        Rectangle visible = new Rectangle(x, y, width, height);

        int backgroundX = 0;
        int backgroundY = 0;
        int backgroundWidth = 0;
        int backgroundHeight = 0;
        int[] backgroundPixels = null;
        boolean rebuildBackground = backgroundDirty || cachedBackgroundBounds == null
                || !cachedBackgroundBounds.contains(visible);
        backgroundDirty = false;
        if (rebuildBackground) {
            int marginX = Math.max(BACKGROUND_OVERSCAN, width / 2);
            int marginY = Math.max(BACKGROUND_OVERSCAN, height / 2);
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
                mainRenderer.paintBackgroundRect(backgroundGraphics, backgroundBounds);
            } finally {
                backgroundGraphics.dispose();
            }
            backgroundPixels = background.getRGB(0, 0, backgroundWidth, backgroundHeight, null, 0, backgroundWidth);
            cachedBackgroundBounds = backgroundBounds;
        }

        BufferedImage dynamicImage = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = dynamicImage.createGraphics();
        try {
            graphics.translate(-x, -y);
            mainRenderer.paintDynamicRect(graphics, visible, overlay(request));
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
                x, y, width, height,
                backgroundX, backgroundY, backgroundWidth, backgroundHeight, backgroundPixels,
                dynamicImage.getRGB(0, 0, width, height, null, 0, width),
                overviewWidth, overviewHeight, overviewPixels,
                x * scaleX, y * scaleY, visible.getWidth() * scaleX, visible.getHeight() * scaleY);
    }

    /**
     * Takes what is drawn on top of the world in this frame.
     *
     * @param request the state of the user interface
     * @return the overlay
     */
    private MapOverlay overlay(MapFrameRequest request) {
        UnmodifiableWorld world = session.getWorld();
        double time = MapOverlay.interpolatedTime(world.getClock().getCurrentTime().ticks(),
                world.getSpeed().getTicksPerSecond(), lastTickTime.getAsLong(), System.currentTimeMillis());
        return new MapOverlay(request.cursor(), request.cursorMessage(), construction.settings().mode(),
                construction.proposedTrack(), construction.targetPoint(),
                request.showCargoAtStations(), request.showStationBorders(),
                messages.quickMessage(), messages.permanentMessage(), time);
    }

    /**
     * A requested frame and the future of its result.
     *
     * @param request what the frame shows
     * @param result completes with the frame
     */
    private record PendingFrame(MapFrameRequest request, CompletableFuture<RenderedFrame> result) {}
}
