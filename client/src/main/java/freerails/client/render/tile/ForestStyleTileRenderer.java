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
 * ForestStyleTileRenderer.java
 *
 */
package freerails.client.render.tile;

import freerails.model.terrain.Terrain;
import freerails.util.geometry.IntPoint2D;
import freerails.model.world.UnmodifiableWorld;

import java.awt.Image;
import java.util.Set;

/**
 * Chooses the icon from whether the tiles to the left and right connect to
 * this tile.
 * <p>
 * The left neighbour is the high bit of the icon index and the right
 * neighbour the low bit. The index is the position of the tile in its row of
 * the image of the terrain type, so the tiles connect to neither, right, left, and both.
 */
public final class ForestStyleTileRenderer extends AbstractTileRenderer {

    /** The number of tiles, one for each combination of the neighbours. */
    public static final int TILES = 4;

    private static final IntPoint2D SHIFT_LEFT = new IntPoint2D(-1, 0);
    private static final IntPoint2D SHIFT_RIGHT = new IntPoint2D(1, 0);

    /**
     * Creates a forest style tile renderer instance.
     *
     * @param tiles the 4 tiles of each variant
     * @param typesTreatedAsSame the types treated as same parameter
     * @param tileModel the tile model parameter
     */
    public ForestStyleTileRenderer(Image[][] tiles, Set<Integer> typesTreatedAsSame, Terrain tileModel) {
        super(tileModel, typesTreatedAsSame, tiles, TILES);
    }

    /**
     * Selects one of the 4 icons from whether the left and right neighbours
     * connect to this tile.
     *
     * @param mapLocation the map coordinate
     * @param world the game world being queried
     * @return the icon index from 0 to 3
     */
    @Override
    protected int selectTileIconIndex(IntPoint2D mapLocation, UnmodifiableWorld world) {
        return (checkTile(IntPoint2D.add(mapLocation, SHIFT_LEFT), world) << 1)
                | checkTile(IntPoint2D.add(mapLocation, SHIFT_RIGHT), world);
    }
}
