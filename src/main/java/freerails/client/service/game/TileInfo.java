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

package freerails.client.service.game;

import freerails.model.economy.Money;
import freerails.model.operations.StationCargoSummary;
import freerails.util.geometry.IntPoint2D;

import java.util.List;
import java.util.Optional;

/**
 * The terrain of a tile and the player's station on it.
 *
 * @param position the tile
 * @param terrainName the terrain's name
 * @param trackCostPerMile the cost of track per mile
 * @param industryCost the cost of building the terrain as an industry, or {@code null}
 * @param supplies the cargo the terrain supplies
 * @param demands the cargo the terrain demands
 * @param conversions the cargo the terrain converts
 * @param station the player's station on the tile, if any
 */
public record TileInfo(IntPoint2D position, String terrainName, Money trackCostPerMile, Money industryCost,
                       List<Supply> supplies, List<Demand> demands, List<Conversion> conversions,
                       Optional<StationInfo> station) {

    /**
     * Cargo the terrain supplies.
     *
     * @param cargo the cargo's name
     * @param carLoadsPerYear the car loads per year
     */
    public record Supply(String cargo, double carLoadsPerYear) {}

    /**
     * Cargo the terrain demands.
     *
     * @param cargo the cargo's name
     * @param tilesNeeded the number of such tiles a station needs to demand the cargo
     */
    public record Demand(String cargo, int tilesNeeded) {}

    /**
     * Cargo the terrain converts.
     *
     * @param from the cargo it takes
     * @param to the cargo it makes
     */
    public record Conversion(String from, String to) {}

    /**
     * The player's station on the tile.
     *
     * @param name the station's name
     * @param cargos the station's cargo lines
     */
    public record StationInfo(String name, List<StationCargoSummary.CargoLine> cargos) {}
}
