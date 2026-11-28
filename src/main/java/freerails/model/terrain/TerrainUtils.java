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

package freerails.model.terrain;

import freerails.util.IdentifiableUtils;
import freerails.model.world.UnmodifiableWorld;
import freerails.util.geometry.IntPoint2D;

import java.util.List;
import java.util.Optional;

/** Utility methods for selecting terrain types. */
public class TerrainUtils {

    /** Prevents instantiation of this utility class. */
    private TerrainUtils() {
    }

    /**
     * Randomly select a terrain type for a terrain tile.
     * <p>
     * Terrain Types are: 0) City (Urban) 1) Refinery (Industry) 2) Village
     * (Urban) 3) Factory (Industry) 4) Clear (Country) 5) Farm (Country) 6)
     * Desert (Country) 7) Ocean (Ocean) 8) Harbour (Ocean) 9) Stock-Yard
     * (Industry) 10) Food_Proc._Plant (Industry) 11) Cattle_Ranch
     * (Resource) 12) Grain_Elevator (Resource) 13) Oil_Well (Resource) 14)
     * Lumber_Mill (Resource) 15) Sugar_Plant. (Resource) 16) River (River)
     * 17) Landing (River) 18) Terminal (Special) 19) Jungle (Country) 20)
     * Hills (Hill) 21) Foothills (Hill) 22) Mountain (Hill)
     *
     * @param type current terrain type identifier
     * @param terrainTypes candidate terrain identifiers to choose from
     * @param non_terrainTypes identifiers that must not be overwritten
     * @return the original type when protected; otherwise usually clear terrain
     *         (identifier {@code 4}), or a randomly selected candidate
     */
    public static int randomizeTerrain(int type, List<Integer> terrainTypes, List<Integer> non_terrainTypes) {
        double value;
        double divide = 1.0 / terrainTypes.size();

        // allow any terrain type to be drawn over except those listed in non_terrainTypes
        if (!non_terrainTypes.contains(type)) {
            double CLEAR_PERCENTAGE = 0.98;
            if (Math.random() < CLEAR_PERCENTAGE) {
                // make the tile Clear
                return 4;
            }
            value = Math.random();

            /*
             * at the moment, this logic produces a balanced and even
             * distribution of the different country tiles (currently 3).
             * somehow it would be better to have the actual proportions of
             * Farms, Jungle and Desert etc vary. dunno how.
             */
            for (int i = 0; i < terrainTypes.size(); i++) {
                if (value > i * divide && value <= (i + 1) * divide) {
                    return terrainTypes.get(i);
                }
            }
        }

        return type;
    }

    /**
     * Checks whether an industry of a terrain type can be built at a location: the location must
     * be on the map and the terrain type must exist and have an industry build cost.
     *
     * @param world world to check in
     * @param location where the industry would be built, or {@code null}
     * @param terrainId terrain type of the industry
     * @return the reason why the industry cannot be built, or empty if it can
     */
    public static Optional<String> checkIndustryBuild(UnmodifiableWorld world, IntPoint2D location, int terrainId) {
        if (location == null || !world.boundsContain(location)) {
            return Optional.of("Select a valid map tile before building an industry.");
        }
        if (!IdentifiableUtils.containsId(terrainId, world.getTerrains())
                || world.getTerrain(terrainId).getIndustryBuildCost() == null) {
            return Optional.of("This industry cannot be built.");
        }
        return Optional.empty();
    }
}
