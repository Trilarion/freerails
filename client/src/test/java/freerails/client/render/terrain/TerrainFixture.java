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

import freerails.model.WorldGenerator;
import freerails.model.terrain.Terrain;
import freerails.model.track.TrackConfiguration;
import freerails.model.track.TrackPiece;
import freerails.model.track.TrackType;
import freerails.model.world.TerrainTile;
import freerails.model.world.World;
import freerails.util.geometry.IntPoint2D;

import java.util.EnumMap;
import java.util.Map;
import java.util.Random;
import java.util.TreeSet;

/**
 * A map of 50 x 50 tiles for the tests of the terrain, at first all clear.
 */
final class TerrainFixture {

    final World world;
    private final Map<TerrainKind, Integer> types = new EnumMap<>(TerrainKind.class);
    private final TrackType trackType;

    /** Creates the map. */
    TerrainFixture() {
        World complete = WorldGenerator.defaultWorld();
        world = WorldGenerator.minimalWorldBuilder(new IntPoint2D(50, 50))
                .setTerrainTypes(new TreeSet<>(complete.getTerrains()))
                .setTrackTypes(new TreeSet<>(complete.getTrackTypes())).build();
        trackType = world.getTrackTypes().iterator().next();
        for (Terrain terrain : world.getTerrains()) {
            types.put(TerrainKind.of(terrain), terrain.getId());
        }
        for (int y = 0; y < 50; y++) {
            for (int x = 0; x < 50; x++) {
                setKind(x, y, TerrainKind.CLEAR);
            }
        }
    }

    /**
     * Changes the terrain of a tile.
     *
     * @param x the column
     * @param y the row
     * @param kind the kind it is drawn as
     */
    void setKind(int x, int y, TerrainKind kind) {
        world.setTile(new IntPoint2D(x, y), new TerrainTile(types.get(kind)));
    }

    /**
     * Changes the track of a tile.
     *
     * @param x the column
     * @param y the row
     * @param directions one bit for each direction
     */
    void setTrack(int x, int y, int directions) {
        IntPoint2D tile = new IntPoint2D(x, y);
        world.setTile(tile, world.getTile(tile).withTrackPiece(directions == 0 ? null
                : new TrackPiece(TrackConfiguration.from8bitTemplate(directions), trackType, 0)));
    }

    /**
     * Fills the map with patches of all kinds and some track.
     *
     * @param seed selects the map
     */
    void fillWithEverything(int seed) {
        Random random = new Random(seed);
        IntPoint2D size = world.getMapSize();
        TerrainKind[] open = {TerrainKind.CLEAR, TerrainKind.JUNGLE, TerrainKind.DESERT, TerrainKind.FARM,
                TerrainKind.HILLS, TerrainKind.FOOTHILLS, TerrainKind.MOUNTAIN, TerrainKind.OCEAN, TerrainKind.JUNGLE};
        TerrainKind[][] patches = new TerrainKind[size.y() / 5 + 1][size.x() / 5 + 1];
        for (TerrainKind[] row : patches) {
            for (int i = 0; i < row.length; i++) {
                row[i] = open[random.nextInt(open.length)];
            }
        }
        for (int y = 0; y < size.y(); y++) {
            for (int x = 0; x < size.x(); x++) {
                setKind(x, y, x % 17 == 9 || y % 19 == 11 ? TerrainKind.RIVER : random.nextInt(8) == 0
                        ? TerrainKind.of(random.nextInt(TerrainKind.values().length)) : patches[y / 5][x / 5]);
                if (random.nextInt(12) == 0) {
                    setTrack(x, y, 1 + random.nextInt(255));
                }
            }
        }
    }

    /**
     * Copies a block and its surroundings.
     *
     * @param x the first column of the block
     * @param y the first row of the block
     * @param size the number of columns and rows
     * @return the copy
     */
    TerrainSnapshot snapshot(int x, int y, int size) {
        return new TerrainSnapshot(new TerrainMap(world), x, y, size);
    }
}
