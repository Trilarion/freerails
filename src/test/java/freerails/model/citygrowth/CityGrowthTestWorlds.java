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


package freerails.model.citygrowth;

import freerails.model.WorldGenerator;
import freerails.model.city.City;
import freerails.model.economy.Money;
import freerails.model.terrain.TerrainCategory;
import freerails.model.track.TrackCategory;
import freerails.model.track.TrackConfiguration;
import freerails.model.track.TrackPiece;
import freerails.model.track.TrackProperty;
import freerails.model.track.TrackType;
import freerails.model.world.TerrainTile;
import freerails.model.world.World;
import freerails.util.geometry.IntPoint2D;

import java.io.IOException;
import java.util.EnumSet;
import java.util.Set;
import java.util.TreeSet;

/**
 * Creates the worlds the city growth tests use.
 */
public final class CityGrowthTestWorlds {

    private CityGrowthTestWorlds() {
    }

    /**
     * Creates a world of clear terrain with the cities.
     * @param cityGrowthEnabled the city growth enabled to use in the test.
     * @param citiesOnMap the cities of the world.
     * @return the world.
     * @throws IOException if the world cannot be created.
     */
    public static World worldWithClearCities(boolean cityGrowthEnabled, City... citiesOnMap) throws IOException {
        TreeSet<City> cities = new TreeSet<>(Set.of(citiesOnMap));
        World template = WorldGenerator.testWorld(true, cities);
        World world = new World.Builder()
                .setRules(template.getRules())
                .setTrackTypes(new TreeSet<>(template.getTrackTypes()))
                .setTerrainTypes(new TreeSet<>(template.getTerrains()))
                .setCargos(new TreeSet<>(template.getCargos()))
                .setCities(cities)
                .setMapSize(template.getMapSize())
                .setCityGrowthEnabled(cityGrowthEnabled)
                .build();
        IntPoint2D mapSize = world.getMapSize();

        TerrainTile tile = new TerrainTile(0);
        for (int x = 0; x < mapSize.x(); x++) {
            for (int y = 0; y < mapSize.y(); y++) {
                world.setTile(new IntPoint2D(x, y), tile);
            }
        }
        return world;
    }

    /**
     * Puts a station that may lie on any terrain on the tile.
     * @param world the world to change.
     * @param location the tile of the station.
     */
    public static void addStation(World world, IntPoint2D location) {
        TrackType stationType = new TrackType(100, "station", TrackCategory.STATION,
                EnumSet.of(TrackProperty.SINGLE), Money.ZERO, Money.ZERO, Money.ZERO,
                EnumSet.allOf(TerrainCategory.class), Set.of("00000001"));
        world.setTile(location, new TerrainTile(world.getTile(location).terrainTypeId(),
                new TrackPiece(TrackConfiguration.getFlatInstance("00000001"), stationType, 0)));
    }
}
