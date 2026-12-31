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

package freerails.model.operations;

import freerails.model.WorldGenerator;
import freerails.model.cargo.CargoBatchBundle;
import freerails.model.city.City;
import freerails.model.player.Player;
import freerails.model.station.Station;
import freerails.model.world.World;
import freerails.util.geometry.IntPoint2D;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;


import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Tests the names of new stations. */
public class StationNamesTest {

    private static final IntPoint2D NEAR_BOSTON = new IntPoint2D(1, 2);
    private static final IntPoint2D NEAR_DENVER = new IntPoint2D(8, 7);

    private final Player player = WorldGenerator.TEST_PLAYER;
    private final Player other = new Player(1, "other player");
    private World world;

    /** Creates a world with two cities and two players. */
    @BeforeEach
    protected void setUp() {
        world = WorldGenerator.testWorld(true, new TreeSet<>(List.of(
                new City(0, "Boston", new IntPoint2D(1, 1)), new City(1, "Denver", new IntPoint2D(8, 8)))));
        world.addPlayer(player);
        world.addPlayer(other);
    }

    /** The first station has the name of the nearest city, wherever that is in the list of cities. */
    @Test
    public void testNearestCity() {
        assertEquals("Boston", StationNames.newStationName(world, NEAR_BOSTON, 0));
        assertEquals("Denver", StationNames.newStationName(world, NEAR_DENVER, 0));
    }

    /** Further stations of a city get additions in a fixed order and then numbers. */
    @Test
    public void testFurtherStations() {
        List<String> names = new ArrayList<>();
        for (int id = 0; id < 9; id++) {
            names.add(addStation(player, id));
        }
        assertEquals(List.of("Denver", "Denver Junction", "Denver Siding", "Denver North", "Denver East",
                "Denver South", "Denver West", "Denver Station #8", "Denver Station #9"), names);
        assertEquals("Boston",
                StationNames.newStationName(world, NEAR_BOSTON, 9), "The other city is not affected.");
    }

    /** The names are unique among the stations of all players. */
    @Test
    public void testStationsOfOtherPlayersCount() {
        addStation(other, 0);
        assertEquals("Denver Junction", addStation(player, 0));
        assertEquals("Denver Siding", addStation(other, 1));
    }

    /** A name that became free is used again. */
    @Test
    public void testFreeNameIsUsedAgain() {
        addStation(player, 0);
        addStation(player, 1);
        world.removeStation(player, 0);
        assertEquals("Denver", addStation(player, 2));
    }

    /** Without cities, the name has the number of the station. */
    @Test
    public void testWithoutCities() {
        World empty = WorldGenerator.testWorld(true);
        assertEquals("Central Station #3", StationNames.newStationName(empty, NEAR_DENVER, 3));
    }

    /** Adds a station near Denver and returns its name. */
    private String addStation(Player owner, int id) {
        String name = StationNames.newStationName(world, NEAR_DENVER, id);
        world.addStation(owner, new Station(id, NEAR_DENVER, name, CargoBatchBundle.EMPTY));
        return name;
    }
}
