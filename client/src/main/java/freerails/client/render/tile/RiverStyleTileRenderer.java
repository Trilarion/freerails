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
 *
 */
package freerails.client.render.tile;

import freerails.model.terrain.Terrain;
import freerails.util.geometry.IntPoint2D;
import freerails.model.world.UnmodifiableWorld;

import java.awt.Image;
import java.util.Set;

/**
 * Selects a tile icon to use based on the type of the tiles to the North, East, South and West.
 */
public final class RiverStyleTileRenderer extends AbstractTileRenderer {

    /** The number of tiles, one for each combination of the neighbours. */
    public static final int TILES = 16;

    /**
     * Offsets of the neighbours that are checked, in the order left, below,
     * right, above. The first neighbour becomes the highest bit of the icon
     * index, which is the position of the tile in its row of the image of the
     * terrain type: above counts 1, right 2, below 4, and left 8. Do not reorder
     * without rearranging the images.
     */
    private static final IntPoint2D[] NEIGHBOURS = {
            new IntPoint2D(-1, 0), new IntPoint2D(0, 1), new IntPoint2D(1, 0), new IntPoint2D(0, -1)};

    /**
     * Creates a river style tile renderer instance.
     *
     * @param tiles the 16 tiles of each variant
     * @param typesTreatedAsSame the types treated as same parameter
     * @param tileModel the tile model parameter
     */
    public RiverStyleTileRenderer(Image[][] tiles, Set<Integer> typesTreatedAsSame, Terrain tileModel) {
        super(tileModel, typesTreatedAsSame, tiles, TILES);
    }

    /**
     * Selects one of the 16 icons from which of the four neighbours connect to
     * this tile, one bit per neighbour (see {@link #NEIGHBOURS}).
     *
     * @param mapLocation the map coordinate
     * @param world the game world being queried
     * @return the icon index from 0 to 15
     */
    @Override
    protected int selectTileIconIndex(IntPoint2D mapLocation, UnmodifiableWorld world) {
        int iconNumber = 0;

        for (IntPoint2D offset : NEIGHBOURS) {
            iconNumber = (iconNumber << 1) | checkTile(IntPoint2D.add(mapLocation, offset), world);
        }

        return iconNumber;
    }
}
