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
import org.tinylog.Logger;
import org.tinylog.TaggedLogger;

/**
 * What a terrain type is drawn as.
 */
enum TerrainKind {

    CLEAR("Clear", Ground.OPEN, 0xa0bc7d),
    JUNGLE("Jungle", Ground.OPEN, 0x649053),
    DESERT("Desert", Ground.OPEN, 0xddca96),
    FARM("Farm", Ground.OPEN, 0xc3bd6e),
    HILLS("Hills", Ground.OPEN, 0xa6af73),
    FOOTHILLS("Foothills", Ground.OPEN, 0xac976d),
    MOUNTAIN("Mountain", Ground.OPEN, 0x959296),
    OCEAN("Ocean", Ground.SEA, 0x3f76a2),
    HARBOR("Harbour", Ground.HARBOR, 0x7db9c7),
    RIVER("River", Ground.RIVER, 0x4785af),
    LANDING("Landing", Ground.RIVER_SITE, 0x4785af),
    CITY("City", Ground.BUILT, 0xbfb8ac),
    VILLAGE("Village", Ground.BUILT, 0xb0b48c),
    REFINERY("Refinery", Ground.BUILT, 0xb4aca2),
    FACTORY("Factory", Ground.BUILT, 0xb4aca2),
    STOCK_YARD("Stock-Yard", Ground.BUILT, 0xc9b184),
    FOOD_PLANT("Food_Proc._Plant", Ground.BUILT, 0xb8b0a4),
    CATTLE_RANCH("Cattle_Ranch", Ground.BUILT, 0xaeb880),
    GRAIN_ELEVATOR("Grain_Elevator", Ground.BUILT, 0xc9b184),
    OIL_WELL("Oil_Well", Ground.BUILT, 0xc9b184),
    LUMBER_MILL("Lumber_Mill", Ground.BUILT, 0xc9b184),
    SUGAR_PLANT("Sugar_Plant.", Ground.BUILT, 0xa3b970),
    TERMINAL("Terminal", Ground.BUILT, 0xb4aca2);

    /** The ground a kind has. */
    private enum Ground { OPEN, SEA, HARBOR, RIVER, RIVER_SITE, BUILT }

    private static final TaggedLogger LOGGER = Logger.tag("TerrainKind");
    private static final TerrainKind[] VALUES = values();

    private final String terrainName;
    private final Ground ground;
    private final int plainColor;

    /**
     * Creates a kind.
     *
     * @param terrainName the name of the terrain type drawn like this
     * @param ground the ground
     * @param plainColor the color of the tile until its picture is ready
     */
    TerrainKind(String terrainName, Ground ground, int plainColor) {
        this.terrainName = terrainName;
        this.ground = ground;
        this.plainColor = plainColor;
    }

    /**
     * Returns the kind of a terrain type: by its name, or by its category if the name is unknown.
     *
     * @param terrain the terrain type
     * @return the kind
     */
    static TerrainKind of(Terrain terrain) {
        for (TerrainKind kind : VALUES) {
            if (kind.terrainName.equals(terrain.getName())) {
                return kind;
            }
        }
        TerrainKind kind = switch (terrain.getCategory()) {
            case URBAN -> VILLAGE;
            case RIVER -> RIVER;
            case OCEAN -> OCEAN;
            case HILL -> HILLS;
            case COUNTRY -> CLEAR;
            case INDUSTRY, RESOURCE, SPECIAL -> TERMINAL;
        };
        LOGGER.warn("There is no drawing of the terrain type {}; it is drawn as {}.", terrain.getName(), kind);
        return kind;
    }

    /**
     * Returns the kind with a number.
     *
     * @param ordinal the kind's ordinal
     * @return the kind
     */
    static TerrainKind of(int ordinal) {
        return VALUES[ordinal];
    }

    /**
     * Returns whether the tile is part of the sea.
     *
     * @return whether it is sea
     */
    boolean isSea() {
        return ground == Ground.SEA || ground == Ground.HARBOR;
    }

    /**
     * Returns whether a river flows through the tile.
     *
     * @return whether it is a river
     */
    boolean isRiver() {
        return ground == Ground.RIVER || ground == Ground.RIVER_SITE;
    }

    /**
     * Returns whether something is built on the tile, so that no trees grow there.
     *
     * @return whether it is built on
     */
    boolean isBuilt() {
        return ground == Ground.BUILT || ground == Ground.HARBOR || ground == Ground.RIVER_SITE;
    }

    /**
     * Returns whether the tile is high ground.
     *
     * @return whether it is one of the hills or a mountain
     */
    boolean isHigh() {
        return this == HILLS || this == FOOTHILLS || this == MOUNTAIN;
    }

    /**
     * Returns whether the ground is desert.
     *
     * @return whether it is a desert or an oil well, which stands in one
     */
    boolean isDry() {
        return this == DESERT || this == OIL_WELL;
    }

    /**
     * Returns the color of the tile until its picture is ready.
     *
     * @return the color
     */
    int plainColor() {
        return plainColor;
    }
}
