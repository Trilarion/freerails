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

package freerails.client.render.asset;

/**
 * How closely the detailed map shows the world. Each level draws the tiles at half the size of the
 * level before, starting with the size of the tile set.
 */
public enum ZoomLevel {

    CLOSE(1), MEDIUM(2), FAR(4);

    private final TileGeometry geometry;

    /**
     * Creates a zoom level.
     *
     * @param divisor by how much the tiles are smaller than those of the tile set
     */
    ZoomLevel(int divisor) {
        geometry = new TileGeometry(TileSetMetadata.loadDefault().tilePixelSize() / divisor);
    }

    /**
     * Returns the pixel positions at this level.
     *
     * @return the geometry
     */
    public TileGeometry geometry() {
        return geometry;
    }

    /**
     * Returns the width and height of a tile.
     *
     * @return the size in pixels
     */
    public int tileSize() {
        return geometry.tileSize();
    }

    /**
     * Returns the next closer level.
     *
     * @return the level, or this one if it is the closest
     */
    public ZoomLevel in() {
        return values()[Math.max(0, ordinal() - 1)];
    }

    /**
     * Returns the next farther level.
     *
     * @return the level, or this one if it is the farthest
     */
    public ZoomLevel out() {
        return values()[Math.min(values().length - 1, ordinal() + 1)];
    }
}
