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

package freerails.client.render.map.detail;

import freerails.client.render.asset.ZoomLevel;
import freerails.client.render.map.MapBackgroundRenderer;
import freerails.client.render.map.MapOverlay;
import freerails.client.render.map.Painter;
import freerails.model.player.Player;
import freerails.util.geometry.IntPoint2D;
import freerails.model.world.UnmodifiableWorld;
import freerails.client.render.GraphicsAssets;
import freerails.client.render.map.BufferedBackgroundRenderer;

import java.awt.*;
import java.io.IOException;
import java.util.List;

/**
 * Draws the main map, that is the terrain, track, trains, station names etc., at the zoom level
 * of each frame.
 */
public class DetailMapRenderer {

    private final UnmodifiableWorld world;
    private final GraphicsAssets graphicsAssets;
    /** The background at the zoom level painted last. */
    private BufferedBackgroundRenderer background;
    private ZoomLevel backgroundZoom;
    /** The layers painted over the background, bottom first. */
    private final List<Painter> overlays;

    /**
     * Creates a detail map renderer instance.
     *
     * @param world the game world being queried
     * @param graphicsAssets the tile-set graphics
     * @param player the local player, whose station cargo is drawn
     * @throws IOException if a cursor image cannot be loaded
     */
    public DetailMapRenderer(UnmodifiableWorld world, GraphicsAssets graphicsAssets, Player player)
            throws IOException {
        this.world = world;
        this.graphicsAssets = graphicsAssets;
        selectBackground(ZoomLevel.CLOSE);

        overlays = List.of(
                new TrainLayerRenderer(world, graphicsAssets),
                new StationBorderRenderer(world),
                new StationCargoRenderer(world, graphicsAssets, player),
                new BuildTrackRenderer(graphicsAssets, world),
                new CursorRenderer(graphicsAssets),
                new MessageRenderer());
    }

    /**
     * Starts an empty background buffer if the zoom level changed.
     *
     * @param zoom the zoom level
     */
    private void selectBackground(ZoomLevel zoom) {
        if (zoom != backgroundZoom) {
            background = new BufferedBackgroundRenderer(new MapBackgroundRenderer(world, graphicsAssets, zoom));
            backgroundZoom = zoom;
        }
    }

    /**
     * Refreshes the background tile at the specified map location.
     *
     * @param tileLocation location of the tile to refresh
     */
    public void refreshTile(IntPoint2D tileLocation) {
        background.refreshTile(tileLocation);
    }

    /**
     * Paints terrain and track imagery for the visible map region.
     *
     * @param g the graphics context used for drawing
     * @param visibleRect the visible area to render
     * @param zoom the zoom level
     */
    public void paintBackgroundRect(Graphics g, Rectangle visibleRect, ZoomLevel zoom) {
        selectBackground(zoom);
        background.paintRect(g, visibleRect);
    }

    /**
     * Paints the trains, stations, planned track, cursor, and messages over the background.
     *
     * @param g the graphics context used for drawing
     * @param visibleRect the visible area to render
     * @param overlay what to draw on top of the world in this frame
     * @param zoom the zoom level
     */
    public void paintDynamicRect(Graphics2D g, Rectangle visibleRect, MapOverlay overlay, ZoomLevel zoom) {
        for (Painter painter : overlays) {
            painter.paint(g, visibleRect, overlay, zoom);
        }
    }

    /**
     * Performs the refresh all operation.
     */
    public void refreshAll() {
        background.refreshAll();
    }
}
