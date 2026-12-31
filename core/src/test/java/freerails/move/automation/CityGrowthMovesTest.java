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


package freerails.move.automation;

import freerails.model.city.City;
import freerails.model.citygrowth.CityGrowthTestWorlds;
import freerails.model.world.TerrainTile;
import freerails.model.world.World;
import freerails.move.Move;
import freerails.util.geometry.IntPoint2D;
import org.junit.jupiter.api.Test;


import java.io.IOException;
import java.util.Optional;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests the move that grows the cities.
 */
public class CityGrowthMovesTest {

    /**
     * Tests that the move grows the cities the same way in every world it is applied to.
     * @throws IOException if the test worlds cannot be created.
     */
    @Test
    public void testMoveGrowsEveryWorldTheSameWay() throws IOException {
        boolean grown = false;
        for (int seed = 0; seed < 20; seed++) {
            World server = worldWithStation(true);
            World client = worldWithStation(true);
            Optional<Move> move = CityGrowthMoves.create(server, new Random(seed));
            if (move.isEmpty()) {
                continue;
            }
            grown = true;
            assertTrue(move.get().applicable(server).isSuccess());
            assertTrue(move.get().applicable(client).isSuccess());
            move.get().apply(server);
            move.get().apply(client);
            assertTilesEqual(server, client);
            assertFalse(move.get().applicable(server).isSuccess());
        }
        assertTrue(grown, "A city with a station grows with some seed");
    }

    /**
     * Tests that no move is created when city growth is disabled.
     * @throws IOException if the test world cannot be created.
     */
    @Test
    public void testNoMoveWhenGrowthIsDisabled() throws IOException {
        World world = worldWithStation(false);
        for (int seed = 0; seed < 20; seed++) {
            assertTrue(CityGrowthMoves.create(world, new Random(seed)).isEmpty());
        }
    }

    private static World worldWithStation(boolean cityGrowthEnabled) throws IOException {
        City city = new City(1, "New York", new IntPoint2D(5, 5));
        World world = CityGrowthTestWorlds.worldWithClearCities(cityGrowthEnabled, city);
        CityGrowthTestWorlds.addStation(world, city.getLocation());
        return world;
    }

    private static void assertTilesEqual(World expected, World actual) {
        IntPoint2D mapSize = expected.getMapSize();
        for (int x = 0; x < mapSize.x(); x++) {
            for (int y = 0; y < mapSize.y(); y++) {
                IntPoint2D location = new IntPoint2D(x, y);
                TerrainTile tile = expected.getTile(location);
                assertEquals(tile, actual.getTile(location));
            }
        }
    }
}
