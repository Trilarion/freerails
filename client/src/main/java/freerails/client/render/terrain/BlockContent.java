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

package freerails.client.render.terrain;

/**
 * What occurs in or near a block, so that the rest need not be calculated.
 *
 * @param sea whether there is sea
 * @param onlySea whether there is nothing but sea
 * @param river whether there is a river
 * @param high whether there are hills or mountains
 * @param dry whether there is desert
 */
record BlockContent(boolean sea, boolean onlySea, boolean river, boolean high, boolean dry) {

    /** The tiles around the block, with its margin, that matter. */
    private static final int REACH = 4;

    /**
     * Looks at the tiles of a block.
     *
     * @param terrain the terrain
     * @param frame the block
     * @return what it contains
     */
    static BlockContent of(TerrainSnapshot terrain, BlockFrame frame) {
        boolean sea = false;
        boolean onlySea = true;
        boolean river = false;
        boolean high = false;
        boolean dry = false;
        for (int y = frame.top - REACH; y < frame.top + frame.tiles + REACH; y++) {
            for (int x = frame.left - REACH; x < frame.left + frame.tiles + REACH; x++) {
                TerrainKind kind = terrain.kindAt(x, y);
                sea |= kind.isSea();
                onlySea &= kind.isSea();
                river |= kind.isRiver();
                high |= kind.isHigh();
                dry |= kind.isDry();
            }
        }
        return new BlockContent(sea, onlySea, river, high, dry);
    }
}
