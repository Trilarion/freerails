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

import freerails.client.render.asset.TileGeometry;
import freerails.client.render.map.MapBackgroundRenderer;
import freerails.client.render.map.MapOverlay;
import freerails.client.render.map.SquareTileBackgroundRenderer;
import freerails.client.render.asset.GraphicsAssets;
import freerails.client.render.map.MapLayerRenderer;
import freerails.client.render.map.MapRenderer;
import freerails.client.render.track.BuildTrackRenderer;
import freerails.client.render.map.Painter;
import freerails.model.player.Player;
import freerails.util.geometry.IntPoint2D;
import freerails.model.world.UnmodifiableWorld;

import java.awt.*;
import java.io.IOException;
import java.util.List;

/**
 * Draws the main map, that is the terrain, track, trains, station names etc.
 */
public class DetailMapRenderer implements MapRenderer {

    private final MapLayerRenderer background;
    private final IntPoint2D mapSizeInPixels;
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
        MapBackgroundRenderer mapBackgroundRenderer = new MapBackgroundRenderer(world, graphicsAssets);
        background = new SquareTileBackgroundRenderer(mapBackgroundRenderer);

        IntPoint2D mapSize = world.getMapSize();
        mapSizeInPixels = IntPoint2D.multiply(mapSize, TileGeometry.TILE_SIZE);

        overlays = List.of(
                new TrainLayerRenderer(world, graphicsAssets),
                new StationBorderRenderer(world),
                new StationCargoRenderer(world, graphicsAssets, player),
                new BuildTrackRenderer(graphicsAssets, world),
                new CursorRenderer(graphicsAssets),
                new MessageRenderer());
    }

    /**
     * Performs the scale operation.
     *
     * @return the scale produced by this method
     */
    @Override
    public float scale() {
        return TileGeometry.TILE_PIXEL_SIZE;
    }

    /**
     * Returns the map size in pixels.
     *
     * @return the map size in pixels produced by this method
     */
    @Override
    public IntPoint2D getMapSizeInPixels() {
        return mapSizeInPixels;
    }

    /**
     * Refreshes the background tile at the specified map location.
     *
     * @param tileLocation location of the tile to refresh
     */
    @Override
    public void refreshTile(IntPoint2D tileLocation) {
        background.refreshTile(tileLocation);
    }

    /**
     * Paints terrain and track imagery for the visible map region.
     *
     * @param g the graphics context used for drawing
     * @param visibleRect the visible area to render
     */
    @Override
    public void paintBackgroundRect(Graphics g, Rectangle visibleRect) {
        background.paintRect(g, visibleRect);
    }

    /**
     * Paints the trains, stations, planned track, cursor, and messages over the background.
     *
     * @param g the graphics context used for drawing
     * @param visibleRect the visible area to render
     * @param overlay what to draw on top of the world in this frame
     */
    public void paintDynamicRect(Graphics2D g, Rectangle visibleRect, MapOverlay overlay) {
        for (Painter painter : overlays) {
            painter.paint(g, visibleRect, overlay);
        }
    }

    /**
     * Performs the refresh all operation.
     */
    @Override
    public void refreshAll() {
        background.refreshAll();
    }
}
