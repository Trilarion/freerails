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

import freerails.client.render.asset.ZoomLevel;
import freerails.client.render.tile.TileRenderer;
import freerails.client.render.tile.TileRendererList;
import freerails.model.world.TerrainTile;
import freerails.model.world.UnmodifiableWorld;
import freerails.util.geometry.IntPoint2D;
import org.tinylog.Logger;
import org.tinylog.TaggedLogger;

import java.awt.*;

/**
 * This inner class represents the terrain of the map.
 */
public final class TerrainLayerRenderer {

    private static final TaggedLogger logger = Logger.tag("TerrainLayerRenderer");

    private final TileRendererList tiles;
    private final UnmodifiableWorld world;
    private final IntPoint2D mapSize;
    private final ZoomLevel zoom;

    /**
     * Creates a terrain layer renderer instance.
     *
     * @param world the game world being queried
     * @param tiles the tiles parameter
     * @param zoom the zoom level
     */
    TerrainLayerRenderer(UnmodifiableWorld world, TileRendererList tiles, ZoomLevel zoom) {
        this.zoom = zoom;
        this.world = world;
        this.tiles = tiles;
        mapSize = world.getMapSize();
    }

    /**
     * Performs the paint tile operation.
     *
     * @param g the graphics context used for drawing
     * @param tileLocation the map coordinate
     */
    public void paintTile(Graphics g, IntPoint2D tileLocation) {
        IntPoint2D screenLocation = zoom.geometry().tileOrigin(tileLocation);

        if (tileLocation.x() >= 0 && tileLocation.x() < mapSize.x() && tileLocation.y() >= 0 && tileLocation.y() < mapSize.y()) {
            TerrainTile terrainTile = world.getTile(tileLocation);

            int typeNumber = terrainTile.terrainTypeId();
            TileRenderer tileRenderer = tiles.getTileRenderer(typeNumber);

            if (null == tileRenderer) {
                logger.warn("No tile renderer for " + typeNumber);
            } else {
                tileRenderer.render(g, zoom, screenLocation, tileLocation, world);
            }
        }
    }

    /**
     * Paints a rectangle of tiles on the supplied graphics context.
     *
     * @param g            The graphics context.
     * @param tilesToPaint The rectangle, measured in tiles, to paint.
     */
    private void paintRectangleOfTiles(Graphics g, Rectangle tilesToPaint) {
        for (int tileX = tilesToPaint.x; tileX < tilesToPaint.x + tilesToPaint.width; tileX++) {
            for (int tileY = tilesToPaint.y; tileY < tilesToPaint.y + tilesToPaint.height; tileY++) {
                paintTile(g, new IntPoint2D(tileX, tileY));
            }
        }
    }

    /**
     * Paint rectangle of tiles.
     * @param g the g
     * @param x the x
     * @param y the y
     * @param width the width
     * @param height the height
     */
    void paintRectangleOfTiles(Graphics g, int x, int y, int width, int height) {
        paintRectangleOfTiles(g, new Rectangle(x, y, width, height));
    }
}
