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

import java.util.Objects;

/**
 * An unchangeable copy of what a block shows, so that it can be drawn on another thread than the
 * one that changes the world. It covers the block and a margin, because the tiles around it have
 * an effect on its picture. Beyond the edge of the map its nearest tiles continue.
 */
final class TerrainSnapshot {

    /** The number of tiles around the block that are part of the copy. */
    static final int MARGIN = 8;

    private final int mapWidth;
    private final int mapHeight;
    private final int left;
    private final int top;
    private final int columns;
    private final int rows;
    private final byte[] kinds;
    private final byte[] tracks;

    /**
     * Copies a part of the map.
     *
     * @param map the map
     * @param x the first column of the block
     * @param y the first row of the block
     * @param size the number of columns and rows of the block
     */
    TerrainSnapshot(TerrainMap map, int x, int y, int size) {
        mapWidth = map.width();
        mapHeight = map.height();
        left = x - MARGIN;
        top = y - MARGIN;
        columns = size + 2 * MARGIN;
        rows = columns;
        kinds = new byte[columns * rows];
        tracks = new byte[columns * rows];
        for (int row = 0; row < rows; row++) {
            for (int column = 0; column < columns; column++) {
                int mapX = left + column;
                int mapY = top + row;
                int cell = row * columns + column;
                kinds[cell] = (byte) map.kindAt(Math.clamp(mapX, 0, mapWidth - 1),
                        Math.clamp(mapY, 0, mapHeight - 1)).ordinal();
                if (isOnMap(mapX, mapY)) {
                    tracks[cell] = (byte) map.trackAt(mapX, mapY);
                }
            }
        }
    }

    /**
     * Returns whether a tile exists.
     *
     * @param x the column
     * @param y the row
     * @return whether it is within the map
     */
    boolean isOnMap(int x, int y) {
        return x >= 0 && y >= 0 && x < mapWidth && y < mapHeight;
    }

    /**
     * Returns the kind of a tile, or of the nearest one if there is no such tile.
     *
     * @param x the column
     * @param y the row
     * @return the kind
     * @throws IndexOutOfBoundsException if the copy does not reach that far
     */
    TerrainKind kindAt(int x, int y) {
        return TerrainKind.of(kinds[cell(x, y)]);
    }

    /**
     * Returns the directions of the track on a tile.
     *
     * @param x the column
     * @param y the row
     * @return one bit for each direction, as in the track configuration; 0 for no track
     * @throws IndexOutOfBoundsException if the copy does not reach that far
     */
    int trackAt(int x, int y) {
        return tracks[cell(x, y)] & 255;
    }

    /**
     * Returns the index of a tile.
     *
     * @param x the column
     * @param y the row
     * @return the index
     */
    private int cell(int x, int y) {
        return Objects.checkIndex(y - top, rows) * columns + Objects.checkIndex(x - left, columns);
    }
}
