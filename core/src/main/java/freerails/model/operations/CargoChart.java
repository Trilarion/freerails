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

import freerails.model.cargo.Cargo;
import freerails.model.cargo.CargoConsumption;
import freerails.model.cargo.CargoConversion;
import freerails.model.cargo.CargoProduction;
import freerails.model.terrain.Terrain;
import freerails.model.world.UnmodifiableWorld;

import java.util.ArrayList;
import java.util.List;

/**
 * Where each cargo type is supplied and demanded, by the rules of the scenario.
 *
 * @param entries one entry for each cargo type, in the order of the world's cargo types
 */
public record CargoChart(List<Entry> entries) {

    /**
     * Copies the entries.
     *
     * @param entries the entries
     */
    public CargoChart {
        entries = List.copyOf(entries);
    }

    /**
     * A cargo type.
     *
     * @param cargo the cargo type
     * @param sources where it is supplied, empty if nothing supplies it
     * @param demands where it is demanded, empty if nothing demands it
     */
    public record Entry(Cargo cargo, List<Source> sources, List<Demand> demands) {

        /**
         * Copies the lists.
         *
         * @param cargo the cargo type
         * @param sources where it is supplied
         * @param demands where it is demanded
         */
        public Entry {
            sources = List.copyOf(sources);
            demands = List.copyOf(demands);
        }
    }

    /**
     * A terrain type that supplies a cargo type.
     *
     * @param terrain the terrain type
     * @param unitsPerYear the cargo units one tile supplies per year, 0 if it makes the cargo from
     *                     raw materials, as much as is delivered of them
     * @param rawMaterials the cargo types of which it makes the cargo, each of them alone, or empty
     */
    public record Source(Terrain terrain, double unitsPerYear, List<Cargo> rawMaterials) {

        /**
         * Copies the raw materials.
         *
         * @param terrain the terrain type
         * @param unitsPerYear the supply of one tile
         * @param rawMaterials the raw materials
         */
        public Source {
            rawMaterials = List.copyOf(rawMaterials);
        }
    }

    /**
     * A terrain type that demands a cargo type.
     *
     * @param terrain the terrain type
     * @param tilesNeeded the number of such tiles that a station needs to demand the cargo
     * @param products the cargo types it makes from the cargo, or empty
     */
    public record Demand(Terrain terrain, int tilesNeeded, List<Cargo> products) {

        /**
         * Copies the products.
         *
         * @param terrain the terrain type
         * @param tilesNeeded the number of tiles
         * @param products the products
         */
        public Demand {
            products = List.copyOf(products);
        }
    }

    /**
     * Collects the sources and demands of every cargo type.
     *
     * @param world the world with the cargo and terrain types
     * @return the chart
     */
    public static CargoChart of(UnmodifiableWorld world) {
        List<Entry> entries = new ArrayList<>();
        for (Cargo cargo : world.getCargos()) {
            List<Source> sources = new ArrayList<>();
            List<Demand> demands = new ArrayList<>();
            for (Terrain terrain : world.getTerrains()) {
                addSources(world, terrain, cargo, sources);
                addDemand(world, terrain, cargo, demands);
            }
            entries.add(new Entry(cargo, sources, demands));
        }
        return new CargoChart(entries);
    }

    /**
     * Adds how a terrain type supplies a cargo type: by itself, from raw materials, or both.
     *
     * @param world the world
     * @param terrain the terrain type
     * @param cargo the cargo type
     * @param sources receives the sources
     */
    private static void addSources(UnmodifiableWorld world, Terrain terrain, Cargo cargo, List<Source> sources) {
        double rate = terrain.getProductions().stream().filter(production -> production.cargoId() == cargo.getId())
                .mapToDouble(CargoProduction::rate).sum();
        if (rate > 0) {
            sources.add(new Source(terrain, rate, List.of()));
        }
        List<Cargo> rawMaterials = terrain.getConversions().stream()
                .filter(conversion -> conversion.productCargoId() == cargo.getId())
                .map(conversion -> world.getCargo(conversion.sourceCargoId())).toList();
        if (!rawMaterials.isEmpty()) {
            sources.add(new Source(terrain, 0, rawMaterials));
        }
    }

    /**
     * Adds the demand of a terrain type for a cargo type. One tile that converts a cargo is enough
     * to demand it, whatever its other demand (see {@link StationCargoSupply}).
     *
     * @param world the world
     * @param terrain the terrain type
     * @param cargo the cargo type
     * @param demands receives the demand
     */
    private static void addDemand(UnmodifiableWorld world, Terrain terrain, Cargo cargo, List<Demand> demands) {
        List<Cargo> products = terrain.getConversions().stream()
                .filter(conversion -> conversion.sourceCargoId() == cargo.getId())
                .map(CargoConversion::productCargoId).distinct().map(world::getCargo).toList();
        if (!products.isEmpty()) {
            demands.add(new Demand(terrain, 1, products));
            return;
        }
        terrain.getConsumptions().stream().filter(consumption -> consumption.cargoId() == cargo.getId())
                .mapToInt(CargoConsumption::prerequisite).min()
                .ifPresent(tiles -> demands.add(new Demand(terrain, tiles, List.of())));
    }
}
