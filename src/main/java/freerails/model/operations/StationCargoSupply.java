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
import freerails.model.cargo.CargoBatch;
import freerails.model.cargo.CargoBatchBundle;
import freerails.model.cargo.CargoConsumption;
import freerails.model.cargo.CargoConversion;
import freerails.model.cargo.CargoProduction;
import freerails.model.station.Station;
import freerails.model.station.StationDemand;
import freerails.model.station.StationSupply;
import freerails.model.terrain.Terrain;
import freerails.model.track.TrackType;
import freerails.model.world.TerrainTile;
import freerails.model.world.UnmodifiableWorld;
import freerails.util.geometry.IntPoint2D;
import freerails.util.geometry.IntRectangle;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;

/**
 * Cargo supply at stations: the supply and demand from the terrain around a station, the
 * cargo that accumulates there each month, and cargo conversion near a station.
 */
public final class StationCargoSupply {

    /** How far below one the demand for a cargo may be and still count as demanded. */
    private static final double DEMAND_TOLERANCE = 1e-9;

    /** Prevents instantiation of this utility class. */
    private StationCargoSupply() {
    }

    /**
     * Scans terrain within the station radius, updates its supply and demand
     * settings, and returns the same station.
     *
     * @param world world providing map and cargo definitions
     * @param trackRuleId track type identifier used to determine station radius
     * @param station station whose cargo settings are recalculated
     * @return the updated station
     */
    public static Station calculateCargoSupplyRateAtStation(UnmodifiableWorld world, int trackRuleId, Station station) {
        TrackType trackType = world.getTrackType(trackRuleId);
        int stationRadius = trackType.getStationRadius();
        IntPoint2D location = station.getLocation();

        int numCargoTypes = world.getCargos().size();
        double[] supplies = new double[numCargoTypes];
        double[] demand = new double[numCargoTypes];

        // Scan the tiles in the station radius.
        int stationDiameter = stationRadius * 2 + 1;

        IntRectangle stationRadiusRect = new IntRectangle(location.x() - stationRadius, location.y() - stationRadius, stationDiameter, stationDiameter);
        IntPoint2D mapSize = world.getMapSize();
        IntRectangle mapRect = new IntRectangle(0, 0, mapSize.x(), mapSize.y());
        IntRectangle tiles2scan = stationRadiusRect.intersection(mapRect);

        // Look at the terrain type of each tile and retrieve the cargo supplied.
        // The station radius determines how many tiles each side we look at.
        for (int i1 = tiles2scan.x(); i1 < tiles2scan.x() + tiles2scan.width(); i1++) {
            for (int j = tiles2scan.y(); j < tiles2scan.y() + tiles2scan.height(); j++) {
                // increment supply and demand
                int tileTypeNumber = world.getTile(new IntPoint2D(i1, j)).terrainTypeId();

                Terrain terrainType = world.getTerrain(tileTypeNumber);

                // Calculate supply.
                List<CargoProduction> production = terrainType.getProductions();

                // loop through the production array and increment
                // the supply rates for the station
                for (CargoProduction aProduction : production) {
                    int cargoIndex = world.getCargoIndex(aProduction.cargoId());
                    supplies[cargoIndex] += aProduction.rate();
                }

                // Now calculate demand.
                List<CargoConsumption> consumption = terrainType.getConsumptions();

                // Each consuming tile contributes 1 / prerequisite of the demand.
                for (CargoConsumption aConsumption : consumption) {
                    int cargoIndex = world.getCargoIndex(aConsumption.cargoId());
                    demand[cargoIndex] += 1.0 / aConsumption.prerequisite();
                }

                // One tile that converts a cargo is enough to demand it.
                for (CargoConversion conversion : terrainType.getConversions()) {
                    int cargoIndex = world.getCargoIndex(conversion.sourceCargoId());
                    demand[cargoIndex] += 1.0;
                }
            }
        }

        Map<Integer, Integer> cargoSupplied = new HashMap<>();
        for (int i = 0; i < numCargoTypes; i++) {
            int cargoId = world.getCargoAtIndex(i).getId();
            cargoSupplied.put(cargoId, (int) supplies[i]);
        }

        // set the supply rates for the current station
        StationSupply stationSupply = new StationSupply(cargoSupplied);
        station.setSupply(stationSupply);


        Set<Integer> demandedCargoIds = new HashSet<>();
        for (int i = 0; i < numCargoTypes; i++) {
            // The tolerance absorbs rounding when fractions such as 1/3 add up to one.
            if (demand[i] >= 1.0 - DEMAND_TOLERANCE) {
                demandedCargoIds.add(world.getCargoAtIndex(i).getId());
            }
        }

        station.setDemandForCargo(new StationDemand(demandedCargoIds));

        return station;
    }

    /**
     * Recalculates a station's supply and demand settings using the track type at the station's location.
     * Unlike {@link #calculateCargoSupplyRateAtStation(UnmodifiableWorld, int, Station)}, the given station is not
     * changed; the result is a copy with the recalculated settings.
     *
     * @param world world providing map, track, and cargo definitions
     * @param station station whose cargo settings are recalculated
     * @return a copy of the station with recalculated supply and demand
     */
    public static Station calculateCargoSupplyRateAtStation(UnmodifiableWorld world, Station station) {
        TerrainTile tile = world.getTile(station.getLocation());
        int trackRuleId = tile.trackPiece().trackType().getId();
        return calculateCargoSupplyRateAtStation(world, trackRuleId, new Station(station));
    }

    /**
     * Calculates the cargo waiting at a station after one month: existing cargo decays by 1/24 and the cargo the
     * station supplies is added for the current month. The station itself is not changed.
     *
     * @param world world providing cargo definitions and the current time
     * @param station station whose waiting cargo is calculated
     * @return the cargo waiting at the station after the monthly update
     */
    public static CargoBatchBundle calculateCargoAtStationAfterMonth(UnmodifiableWorld world, Station station) {
        StationSupply supply = station.getSupply();
        CargoBatchBundle after = new CargoBatchBundle(station.getCargoBatchBundle());
        int stationId = station.getId();

        for (CargoBatch cargoBatch: after.getCargoBatches()) {
            int amount = after.getAmount(cargoBatch);

            if (amount > 0) {
                // (23/24)^12 = 0.60
                after.setAmount(cargoBatch, amount * 23 / 24);
            }
        }

        int month = world.getClock().getCurrentMonth();

        for (Cargo cargo : world.getCargos()) {
            int cargoId = cargo.getId();
            int amountSupplied = supply.getSupply(cargoId);

            if (amountSupplied > 0) {
                CargoBatch cargoBatch = new CargoBatch(
                        cargoId, station.getLocation(), world.getClock().getCurrentTime(), stationId);
                int amountAlready = after.getAmount(cargoBatch);
                int amountAfter = calculateAmountToAddPerMonth(amountSupplied, month) + amountAlready;
                after.setAmount(cargoBatch, amountAfter);
            }
        }

        return after;
    }

    /**
     * If, say, 14 units get added each year, some month we should add 1 and
     * others we should add 2 such that over the year exactly 14 units get
     * added.
     * <p>
     * Note: January is 0
     *
     * @param amountSuppliedPerYear the number of cargo units supplied over a year
     * @param month the zero-based month for which to calculate the amount
     * @return the cargo quantity to add during the specified month
     */
    public static int calculateAmountToAddPerMonth(int amountSuppliedPerYear, int month) {
        // This calculation actually delivers the requirement of rounding sometimes up and sometimes down.
        return amountSuppliedPerYear * (month + 1) / 12 - amountSuppliedPerYear * month / 12;
    }

    /**
     * Finds the product cargo produced by terrain within a station's service
     * radius for the specified source cargo.
     *
     * @param world world providing map and terrain definitions
     * @param station station whose service area is scanned
     * @param sourceCargoId source cargo identifier
     * @return the product cargo identifier, or empty if no conversion applies
     */
    public static OptionalInt cargoConversionAtStation(UnmodifiableWorld world, Station station, int sourceCargoId) {
        int trackTypeId = world.getTile(station.getLocation()).trackPiece().trackType().getId();
        int stationRadius = world.getTrackType(trackTypeId).getStationRadius();
        IntPoint2D location = station.getLocation();
        int stationDiameter = stationRadius * 2 + 1;
        IntRectangle stationRadiusRect = new IntRectangle(location.x() - stationRadius, location.y() - stationRadius,
                stationDiameter, stationDiameter);
        IntPoint2D mapSize = world.getMapSize();
        IntRectangle tilesToScan = stationRadiusRect.intersection(new IntRectangle(0, 0, mapSize.x(), mapSize.y()));
        OptionalInt productCargoId = OptionalInt.empty();

        for (int x = tilesToScan.x(); x < tilesToScan.x() + tilesToScan.width(); x++) {
            for (int y = tilesToScan.y(); y < tilesToScan.y() + tilesToScan.height(); y++) {
                Terrain terrain = world.getTerrain(world.getTile(new IntPoint2D(x, y)).terrainTypeId());
                for (CargoConversion conversion : terrain.getConversions()) {
                    if (conversion.sourceCargoId() == sourceCargoId) {
                        productCargoId = OptionalInt.of(conversion.productCargoId());
                    }
                }
            }
        }

        return productCargoId;
    }
}
