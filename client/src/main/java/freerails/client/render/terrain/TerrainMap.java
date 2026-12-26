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

import freerails.model.terrain.Terrain;
import freerails.model.world.TerrainTile;
import freerails.model.world.UnmodifiableWorld;
import freerails.util.geometry.IntPoint2D;

import java.util.HashMap;
import java.util.Map;

/**
 * What the terrain blocks need to know of the world: the kind of each tile and the directions of
 * its track. It is a copy that is compared with the world when tiles change, so that changes which
 * do not affect the picture, such as another type of track, cost nothing. Confined to the thread
 * that may read the world.
 */
final class TerrainMap {

    /** What is new on a tile. */
    enum Change { NONE, TRACK, TERRAIN }

    private final UnmodifiableWorld world;
    private final int width;
    private final int height;
    private final Map<Integer, TerrainKind> kindsOfTypes = new HashMap<>();
    private final byte[] kinds;
    private final byte[] tracks;

    /**
     * Copies a world.
     *
     * @param world the world
     */
    TerrainMap(UnmodifiableWorld world) {
        this.world = world;
        IntPoint2D size = world.getMapSize();
        width = size.x();
        height = size.y();
        for (Terrain terrain : world.getTerrains()) {
            kindsOfTypes.put(terrain.getId(), TerrainKind.of(terrain));
        }
        kinds = new byte[width * height];
        tracks = new byte[width * height];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                update(x, y);
            }
        }
    }

    /**
     * Copies a tile again.
     *
     * @param x the column
     * @param y the row
     * @return what changed
     */
    Change update(int x, int y) {
        TerrainTile tile = world.getTile(new IntPoint2D(x, y));
        byte kind = (byte) kindsOfTypes.get(tile.terrainTypeId()).ordinal();
        byte track = tile.trackPiece() == null ? 0
                : (byte) tile.trackPiece().trackConfiguration().get8bitTemplate();
        int cell = y * width + x;
        Change change = kind != kinds[cell] ? Change.TERRAIN : track != tracks[cell] ? Change.TRACK : Change.NONE;
        kinds[cell] = kind;
        tracks[cell] = track;
        return change;
    }

    /**
     * Returns the number of columns.
     *
     * @return the width of the map in tiles
     */
    int width() {
        return width;
    }

    /**
     * Returns the number of rows.
     *
     * @return the height of the map in tiles
     */
    int height() {
        return height;
    }

    /**
     * Returns the kind of a tile.
     *
     * @param x the column
     * @param y the row
     * @return the kind
     */
    TerrainKind kindAt(int x, int y) {
        return TerrainKind.of(kinds[y * width + x]);
    }

    /**
     * Returns the directions of the track on a tile.
     *
     * @param x the column
     * @param y the row
     * @return one bit for each direction, or 0 for no track
     */
    int trackAt(int x, int y) {
        return tracks[y * width + x] & 255;
    }
}
