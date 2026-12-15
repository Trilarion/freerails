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
 * Paints a tile that looks the same whatever its neighbours are.
 */
public class StandardTileRenderer extends AbstractTileRenderer {

    /**
     * Creates a standard tile renderer instance.
     *
     * @param tiles the single tile of each variant
     * @param typesTreatedAsSame the types treated as same parameter
     * @param terrainType the terrain type parameter
     */
    public StandardTileRenderer(Image[][] tiles, Set<Integer> typesTreatedAsSame, Terrain terrainType) {
        super(terrainType, typesTreatedAsSame, tiles, 1);
    }

    /**
     * Selects the tile icon index.
     * @param mapLocation the map location
     * @param world the world
     * @return the index of the selected tile icon
     */
    @Override
    protected int selectTileIconIndex(IntPoint2D mapLocation, UnmodifiableWorld world) {
        return 0;
    }
}
