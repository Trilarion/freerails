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

import freerails.model.world.UnmodifiableWorld;
import freerails.model.city.City;
import freerails.util.geometry.IntPoint2D;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;

/**
 * Plans the turn-based growth of cities with stations, without changing the world.
 * <p>
 * The plan is the result of the random growth: the server plans it once and sends the
 * terrain changes as moves, so that every world grows its cities the same way.
 */
public class CityGrowth {

    private final UnmodifiableWorld world;
    private final Random random;
    private final CityTilePositioner tilePositioner;

    /**
     * Creates a city-growth planner for the supplied world.
     *
     * @param world world whose cities may grow
     * @param random the source of the random growth choices
     */
    public CityGrowth(UnmodifiableWorld world, Random random) {
        this.world = world;
        this.random = random;
        tilePositioner = new CityTilePositioner(world, random);
    }

    /**
     * Plans the growth of cities that have at least one station and fewer than 16 developed
     * tiles, using the configured random growth chances. Each such city gains at most one
     * tile on a clear tile of its area. Cities whose areas overlap see the tiles planned for
     * the cities before them, so no tile is planned twice.
     *
     * @return the new terrain identifiers by location, in the order of the cities
     */
    public Map<IntPoint2D, Integer> plan() {
        /*
         * At some stage this will be refined to take into account how much
         * cargo has been picked up and delivered and what city tiles are
         * already present.
         */
        Map<IntPoint2D, Integer> planned = new LinkedHashMap<>();
        for (City city : world.getCities()) {
            CityModel cityModel = new CityModel();
            cityModel.loadFromMap(world, city.getId(), planned);

            if (cityModel.getUrbanCityTiles().size() + cityModel.getIndustryCityTiles().size()
                    + cityModel.getResourceCityTiles().size() < 16 && cityModel.getStations() > 0) {
                switch (random.nextInt(10)) {
                    case 0:
                    case 1:
                        tilePositioner.addResourceTile(cityModel);
                        break;
                    case 2:
                    case 3:
                    case 4:
                    case 5:
                        tilePositioner.addUrbanTile(cityModel);
                        break;
                    case 6:
                        tilePositioner.addIndustryTile(cityModel);
                        break;
                    default:
                        break;
                }
                planned.putAll(cityModel.getAddedTiles());
            }
        }
        return Collections.unmodifiableMap(planned);
    }
}
