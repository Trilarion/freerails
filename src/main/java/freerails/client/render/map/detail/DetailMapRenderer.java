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
import freerails.client.render.map.SquareTileBackgroundRenderer;
import freerails.client.render.asset.GraphicsAssets;
import freerails.client.render.map.MapLayerRenderer;
import freerails.client.render.map.MapRenderer;
import freerails.client.render.track.BuildTrackRenderer;
import freerails.client.render.map.Painter;
import freerails.client.session.GameSession;
import freerails.util.geometry.IntPoint2D;
import freerails.model.world.UnmodifiableWorld;

import java.awt.*;

/**
 * Draws the main map, that is the terrain, track, trains, station names etc.
 */
public class DetailMapRenderer implements MapRenderer {

    private final MapLayerRenderer background;
    private final IntPoint2D mapSizeInPixels;
    private final TrainLayerRenderer trainsView;
    private final StationBorderRenderer stationNames;
    private final BuildTrackRenderer buildTrackRenderer;
    private final Painter stationBoxes;

    /**
     * Creates a detail map renderer instance.
     *
     * @param world the game world being queried
     * @param graphicsAssets the tile-set graphics
     * @param gameSession the client model that provides current game state
     */
    public DetailMapRenderer(UnmodifiableWorld world, GraphicsAssets graphicsAssets, GameSession gameSession) {
        trainsView = new TrainLayerRenderer(world, graphicsAssets, gameSession.getProperties());

        MapBackgroundRenderer mapBackgroundRenderer = new MapBackgroundRenderer(world, graphicsAssets);
        background = new SquareTileBackgroundRenderer(mapBackgroundRenderer);

        IntPoint2D mapSize = world.getMapSize();
        mapSizeInPixels = IntPoint2D.multiply(mapSize, TileGeometry.TILE_SIZE);

        stationNames = new StationBorderRenderer(world, gameSession.getProperties());
        buildTrackRenderer = new BuildTrackRenderer(graphicsAssets, gameSession);
        stationBoxes = new StationCargoRenderer(world, graphicsAssets, gameSession);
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
     * Paints trains and other dynamic overlays for the visible map region.
     *
     * @param g the graphics context used for drawing
     * @param visibleRect the visible area to render
     */
    @Override
    public void paintDynamicRect(Graphics g, Rectangle visibleRect) {
        trainsView.paint((Graphics2D) g, visibleRect);
        stationNames.paintStationBorders((Graphics2D) g, visibleRect);
        stationBoxes.paint((Graphics2D) g, visibleRect);
        buildTrackRenderer.paint((Graphics2D) g, null);
    }

    /**
     * Performs the refresh all operation.
     */
    @Override
    public void refreshAll() {
        background.refreshAll();
    }
}
