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
 * SpecialTileRenderer.java
 *
 */
package freerails.client.render.tile;

import freerails.client.render.asset.ZoomLevel;
import freerails.model.terrain.Terrain;
import freerails.util.geometry.IntPoint2D;
import freerails.model.world.UnmodifiableWorld;
import org.tinylog.Logger;
import org.tinylog.TaggedLogger;

import java.awt.*;
import java.util.Set;

/**
 * A special tile's icon gets drawn over the icon of a normal tile.
 */
public class SpecialTileRenderer extends AbstractTileRenderer {

    private static final TaggedLogger logger = Logger.tag("SpecialTileRenderer");
    private final TileRenderer parentRenderer;

    /**
     * Creates a special tile renderer instance.
     *
     * @param tiles the single icon of each variant
     * @param treatTypeAsSame the treat type as same parameter
     * @param tileModel the tile model parameter
     * @param parentRenderer renders the tile underneath, or {@code null}
     */
    public SpecialTileRenderer(Image[][] tiles, Set<Integer> treatTypeAsSame, Terrain tileModel, TileRenderer parentRenderer) {
        super(tileModel, treatTypeAsSame, tiles, 1);
        this.parentRenderer = parentRenderer;
    }

    /**
     * Performs the render operation.
     *
     * @param g the graphics context used for drawing
     * @param zoom the zoom level
     * @param renderLocation the pixel position of the tile
     * @param mapLocation the map coordinate
     * @param world the game world being queried
     */
    @Override
    public void render(Graphics g, ZoomLevel zoom, IntPoint2D renderLocation, IntPoint2D mapLocation, UnmodifiableWorld world) {
        if (parentRenderer != null) {
            parentRenderer.render(g, zoom, renderLocation, mapLocation, world);
        } else {
            logger.warn("No parent renderer");
        }

        super.render(g, zoom, renderLocation, mapLocation, world);
    }

    /**
     * Selects the tile icon index.
     *
     * @param mapLocation the map coordinate
     * @param world the game world being queried
     * @return the tile icon index produced by this method
     */
    @Override
    protected int selectTileIconIndex(IntPoint2D mapLocation, UnmodifiableWorld world) {
        return 0;
    }
}
