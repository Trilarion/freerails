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

/*
 *  MapBackgroundRenderer.java
 *
 *  Created on 06 August 2001, 17:21
 */
package freerails.client.render.map;

import freerails.client.render.asset.ZoomLevel;
import freerails.client.render.terrain.TerrainBlocks;
import freerails.util.geometry.IntPoint2D;
import freerails.model.world.UnmodifiableWorld;
import freerails.client.render.GraphicsAssets;

import java.awt.*;

/**
 * Encapsulates the objects that make-up and paint the background of
 * the map view. At present it is composed of two layers: the terrain layer and
 * the track layer.
 */
public class MapBackgroundRenderer implements MapLayerRenderer {

    /**
     * The terrain layer.
     */
    private final TerrainBlocks terrain;

    /**
     * The track layer.
     */
    private final TrackLayerRenderer trackLayer;
    private final ZoomLevel zoom;
    private final int tileSize;
    /*
     * Used to avoid having to create a new rectangle for each call to the paint
     * methods.
     */
    private Rectangle clipRectangle = new Rectangle();

    /**
     * Creates a map background renderer instance.
     *
     * @param world the game world being queried
     * @param graphicsAssets the tile-set graphics
     * @param terrain the terrain below the track
     * @param zoom the zoom level
     */
    public MapBackgroundRenderer(UnmodifiableWorld world, GraphicsAssets graphicsAssets, TerrainBlocks terrain,
                                 ZoomLevel zoom) {
        this.terrain = terrain;
        this.zoom = zoom;
        tileSize = zoom.tileSize();
        trackLayer = new TrackLayerRenderer(world, graphicsAssets, zoom);
    }

    /**
     * Performs the paint tile operation.
     *
     * @param g the graphics context used for drawing
     * @param tileLocation the map coordinate
     */
    @Override
    public void paintTile(Graphics g, IntPoint2D tileLocation) {
        terrain.paint(g, new Rectangle(tileLocation.x() * tileSize, tileLocation.y() * tileSize, tileSize, tileSize), zoom);
        trackLayer.paintTile(g, tileLocation);
    }

    /**
     * A portion of the map has changed, redraw the map.
     *
     * @param g the graphics context used for drawing
     * @param visibleRect the visible area to render
     */
    @Override
    public void paintRect(Graphics g, Rectangle visibleRect) {
        clipRectangle = g.getClipBounds(clipRectangle);

        int x = clipRectangle.x / tileSize;
        int y = clipRectangle.y / tileSize;
        int width = clipRectangle.width / tileSize + 2;
        int height = clipRectangle.height / tileSize + 2;

        terrain.paint(g, clipRectangle, zoom);
        trackLayer.paintRectangleOfTiles(g, new IntPoint2D(x, y), width, height);
    }

}