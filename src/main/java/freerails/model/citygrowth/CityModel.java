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

import freerails.model.terrain.Terrain;
import freerails.model.terrain.TerrainCategory;
import freerails.model.track.TrackPiece;
import freerails.model.world.TerrainTile;
import freerails.util.geometry.IntPoint2D;
import freerails.model.world.UnmodifiableWorld;
import freerails.model.world.World;

import freerails.util.geometry.IntRectangle;
import freerails.model.city.City;
import java.util.*;
import java.util.function.BiConsumer;

/**
 * Collects the terrain tiles and station count in a city area, adds tiles to it, and can write
 * the tiles back to the world.
 */
public class CityModel {

    private final Map<IntPoint2D, Integer> urbanCityTiles = new HashMap<>();
    private final Map<IntPoint2D, Integer> industryCityTiles = new HashMap<>();
    private final List<Terrain> industriesNotAtCity = new ArrayList<>();
    private final Map<IntPoint2D, Integer> resourceCityTiles = new HashMap<>();
    private final List<IntPoint2D> clearTiles = new ArrayList<>();
    private final Map<IntPoint2D, TrackPiece> trackOnClearTiles = new HashMap<>();
    private final Map<IntPoint2D, Integer> addedTiles = new LinkedHashMap<>();
    private int stations = 0;

    /**
     * Creates an empty city model; {@link #loadFromMap} fills it.
     */
    public CityModel() {
    }

    /**
     * Replaces a randomly selected available clear tile with the specified
     * urban, industry, or resource terrain type. A clear tile with track is only
     * available if the track may stay on the new terrain. Nothing is added if no
     * clear tile is available.
     *
     * @param terrainType terrain definition to place
     * @param random the source of the random choice of the tile
     * @throws IllegalArgumentException if the terrain is a country type
     */
    public void addTile(Terrain terrainType, Random random) {
        TerrainCategory category = terrainType.getCategory();
        if (category == TerrainCategory.COUNTRY) {
            throw new IllegalArgumentException("call remove(.) to replace a city tile with a country tile!");
        }
        List<IntPoint2D> available = new ArrayList<>();
        for (IntPoint2D location : clearTiles) {
            // The same rule as PlacementRules.checkTerrainChange: the track must suit the new terrain.
            TrackPiece track = trackOnClearTiles.get(location);
            if (track == null || track.trackType().canBuildOnThisTerrainType(category)) {
                available.add(location);
            }
        }
        if (available.isEmpty()) {
            return;
        }
        // Pick a spot at random at which to place the tile.
        IntPoint2D p = available.get(random.nextInt(available.size()));
        clearTiles.remove(p);
        addedTiles.put(p, terrainType.getId());

        switch (category) {
            case URBAN:
                urbanCityTiles.put(p, terrainType.getId());
                break;
            case INDUSTRY:
                industryCityTiles.put(p, terrainType.getId());
                industriesNotAtCity.remove(terrainType);
                break;
            case RESOURCE:
                resourceCityTiles.put(p, terrainType.getId());
                break;
            default:
                break;
        }
    }

    /**
     * Rebuilds the model's tile collections from the clipped 7-by-7 area around
     * a city and counts stations there.
     *
     * @param world world supplying map, city, and terrain data
     * @param cityID identifier of the city whose area is analyzed
     */
    public void loadFromMap(UnmodifiableWorld world, int cityID) {
        loadFromMap(world, cityID, Map.of());
    }

    /**
     * Rebuilds the model's tile collections from the clipped 7-by-7 area around
     * a city and counts stations there, as if the planned terrain changes had
     * already been made.
     *
     * @param world world supplying map, city, and terrain data
     * @param cityID identifier of the city whose area is analyzed
     * @param plannedTerrain terrain identifiers by location that replace the world's terrain
     */
    public void loadFromMap(UnmodifiableWorld world, int cityID, Map<IntPoint2D, Integer> plannedTerrain) {
        // Reset lists of tiles.
        urbanCityTiles.clear();
        industryCityTiles.clear();
        clearTiles.clear();
        trackOnClearTiles.clear();
        resourceCityTiles.clear();
        addedTiles.clear();

        // Set up the list of industries not at the city.
        industriesNotAtCity.clear();

        for (Terrain terrainType : world.getTerrains()) {
            if (terrainType.getCategory().equals(TerrainCategory.INDUSTRY)) {
                industriesNotAtCity.add(terrainType);
            }
        }

        stations = 0;

        // Identify city's bounds.
        IntPoint2D mapSize = world.getMapSize();
        IntRectangle mapRect = new IntRectangle(0, 0, mapSize.x(), mapSize.y());
        City city = world.getCity(cityID);
        IntPoint2D topleft = IntPoint2D.subtract(city.getLocation(), new IntPoint2D(3, 3));
        IntRectangle cityArea = new IntRectangle(topleft.x(), topleft.y(), 7, 7);
        cityArea = cityArea.intersection(mapRect);

        // Count tile types.
        for (int x = cityArea.x(); x < cityArea.x() + cityArea.width(); x++) {
            for (int y = cityArea.y(); y < cityArea.y() + cityArea.height(); y++) {
                IntPoint2D location = new IntPoint2D(x, y);
                TerrainTile tile = world.getTile(location);

                // Count the number of stations at the city.
                if (tile.trackPiece() != null && tile.trackPiece().trackType().isStation()) {
                    stations++;
                }

                int terrainTypeId = plannedTerrain.getOrDefault(location, tile.terrainTypeId());
                Terrain type = world.getTerrain(terrainTypeId);

                switch (type.getCategory()) {
                    case URBAN:
                        urbanCityTiles.put(location, type.getId());
                        break;
                    case INDUSTRY:
                        industryCityTiles.put(location, type.getId());
                        industriesNotAtCity.remove(type);
                        break;
                    case COUNTRY:
                        clearTiles.add(location);
                        if (tile.trackPiece() != null) {
                            trackOnClearTiles.put(location, tile.trackPiece());
                        }
                        break;
                    case RESOURCE:
                        resourceCityTiles.put(location, type.getId());
                        break;
                }
            }
        }
    }

    /**
     * Writes the urban, industry, and resource assignments to the world while
     * preserving each affected tile's track piece.
     *
     * @param world mutable world to update
     */
    public void writeToMap(World world) {
        BiConsumer<IntPoint2D, Integer> f = (location, terrainTypeId) -> {
            TerrainTile terrainTile = world.getTile(location);
            terrainTile = new TerrainTile(terrainTypeId, terrainTile.trackPiece());
            world.setTile(location, terrainTile);
        };
        urbanCityTiles.forEach(f);
        industryCityTiles.forEach(f);
        resourceCityTiles.forEach(f);
    }

    /**
     * Returns the tiles added since the model was loaded, in the order they were added.
     *
     * @return the added tile locations mapped to their terrain identifiers
     */
    public Map<IntPoint2D, Integer> getAddedTiles() {
        return Collections.unmodifiableMap(addedTiles);
    }

    /**
     * Returns the mutable map of urban tile locations to terrain identifiers.
     *
     * @return urban tile locations mapped to terrain identifiers
     */
    public Map<IntPoint2D, Integer> getUrbanCityTiles() {
        return urbanCityTiles;
    }

    /**
     * Returns the mutable map of industry tile locations to terrain identifiers.
     *
     * @return industry tile locations mapped to terrain identifiers
     */
    public Map<IntPoint2D, Integer> getIndustryCityTiles() {
        return industryCityTiles;
    }

    /**
     * Returns the mutable list of industry types not currently placed here.
     *
     * @return industry terrain types not placed in the city
     */
    public List<Terrain> getIndustriesNotAtCity() {
        return industriesNotAtCity;
    }

    /**
     * Returns the mutable map of resource tile locations to terrain identifiers.
     *
     * @return resource tile locations mapped to terrain identifiers
     */
    public Map<IntPoint2D, Integer> getResourceCityTiles() {
        return resourceCityTiles;
    }

    /**
     * Returns the mutable list of clear locations available for city growth.
     *
     * @return clear map locations available for development
     */
    public List<IntPoint2D> getClearTiles() {
        return clearTiles;
    }

    /**
     * Returns the number of stations within this city's bounds.
     *
     * @return the number of stations
     */
    public int getStations() {
        return stations;
    }
}
