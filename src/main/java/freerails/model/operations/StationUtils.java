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
import freerails.model.player.Player;
import freerails.model.terrain.Terrain;
import freerails.model.world.TerrainTile;
import freerails.model.map.TileTransition;
import freerails.model.terrain.city.CityUtils;
import freerails.model.track.TrackPiece;
import freerails.model.track.TrackType;
import freerails.model.world.UnmodifiableWorld;
import freerails.util.geometry.IntPoint2D;
import org.jetbrains.annotations.NotNull;

import freerails.util.geometry.IntRectangle;
import freerails.model.station.Station;
import freerails.model.station.StationDemand;
import freerails.model.station.StationSupply;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;

/**
 * Provides station lookup, naming, and nearby-terrain cargo configuration
 * operations.
 */
public final class StationUtils {

    public static final int NOT_FOUND = Integer.MIN_VALUE;
    public static final int MAX_DISTANCE_TO_SELECT_SQUARED = 20 * 20;
    public static final List<String> stationAlternatives = Arrays.asList("Junction", "Siding", "North", "East", "South", "West");
    /** How far below one the demand for a cargo may be and still count as demanded. */
    private static final double DEMAND_TOLERANCE = 1e-9;

    /** Prevents instantiation of this utility class. */
    private StationUtils() {
    }

    /**
     * Finds the closest station owned by the player at a squared distance
     * strictly below the configured selection threshold.
     *
     * @param world world containing the stations
     * @param player owner whose stations are searched
     * @param location map location from which distance is measured
     * @return nearest station identifier, or {@link #NOT_FOUND} if none is in
     *         range
     */
    public static int findNearestStation(@NotNull UnmodifiableWorld world, @NotNull Player player, @NotNull IntPoint2D location) {
        // Find nearest station.
        int distanceToClosestSquared = Integer.MAX_VALUE;

        int nearestStation = StationUtils.NOT_FOUND;

        for (Station station: world.getStations(player)) {
            IntPoint2D delta = IntPoint2D.subtract(location, station.getLocation());
            int distanceSquared = delta.x() * delta.x() + delta.y() * delta.y();

            if (distanceSquared < distanceToClosestSquared && StationUtils.MAX_DISTANCE_TO_SELECT_SQUARED > distanceSquared) {
                distanceToClosestSquared = distanceSquared;
                nearestStation = station.getId();
            }
        }

        return nearestStation;
    }

    /**
     * Finds the nearest other station owned by the player in the specified
     * direction from a starting station.
     *
     * @param world world containing the stations
     * @param player owner whose stations are searched
     * @param startStation identifier of the origin station
     * @param direction direction in which to search
     * @return nearest matching station identifier, or {@link #NOT_FOUND}
     */
    public static int findNearestStationInDirection(@NotNull UnmodifiableWorld world, @NotNull Player player, int startStation, TileTransition direction) {
        int distanceToClosestSquared = Integer.MAX_VALUE;
        Station currentStation = world.getStation(player, startStation);

        int nearestStation = NOT_FOUND;

        for (Station station: world.getStations(player)) {
            IntPoint2D delta = IntPoint2D.subtract(station.getLocation(), currentStation.getLocation());
            int distanceSquared = delta.x() * delta.x() + delta.y() * delta.y();
            boolean closer = distanceSquared < distanceToClosestSquared;
            boolean notTheSameStation = startStation != station.getId();
            boolean inRightDirection = isInRightDirection(direction, delta);

            if (closer && inRightDirection && notTheSameStation) {
                distanceToClosestSquared = distanceSquared;
                nearestStation = station.getId();
            }
        }

        return nearestStation;
    }

    /**
     * Tests whether a displacement is aligned with a direction: diagonal
     * directions require matching signs on both axes, while cardinal
     * directions require the displacement to be longer on the corresponding
     * axis.
     *
     * @param direction direction to test against
     * @param delta displacement from the starting station
     * @return {@code true} when the displacement is in the direction's sector
     */
    private static boolean isInRightDirection(TileTransition direction, IntPoint2D delta) {
        boolean isDiagonal = direction.deltaX * direction.deltaY != 0;
        boolean sameXDirection = direction.deltaX * delta.x() > 0;
        boolean sameYDirection = direction.deltaY * delta.y() > 0;
        boolean deltaXisLongerThanDeltaY = delta.x() * delta.x() < delta.y() * delta.y();

        if (isDiagonal) {
            return sameXDirection && sameYDirection;
        }
        if (0 == direction.deltaX) {
            return deltaXisLongerThanDeltaY && sameYDirection;
        }
        return !deltaXisLongerThanDeltaY && sameXDirection;
    }

    /**
     * Checks every player's stations for an exact name match.
     *
     * @param world world containing station names
     * @param name name to search for
     * @return {@code true} if any station already uses the name
     */
    public static boolean existsStationName(@NotNull UnmodifiableWorld world, @NotNull String name) {
        // for all players
        for (Player player: world.getPlayers()) {
            // for all stations of the player
            for (Station station: world.getStations(player)) {
                if (name.equals(station.getStationName())) {
                    // station already exists with that name
                    return true;
                }
            }
        }
        // no stations exist with that name
        return false;
    }

    /**
     * Returns the requested name if unused, or appends a standard alternative
     * or numbered suffix to make it unique.
     *
     * @param world world containing station names
     * @param name preferred base name
     * @return a name not currently used by a station
     */
    public static String createStationName(@NotNull UnmodifiableWorld world, @NotNull String name) {
        boolean found;
        String tempName = null;

        found = StationUtils.existsStationName(world, name);

        if (!found) {
            return name;
        }
        // a station with that name already exists, so we need to find another
        // name
        for (String stationAlternative : StationUtils.stationAlternatives) {
            tempName = name + ' ' + stationAlternative;
            found = StationUtils.existsStationName(world, tempName);
            if (!found) {
                return tempName;
            }
        }

        int j = 7; // for number of names that have already been used

        while (found) {
            j++;
            tempName = name + "Station #" + j;
            found = StationUtils.existsStationName(world, tempName);
        }

        return tempName;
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

    /**
     * Tests whether the map tile is occupied by a station track type.
     *
     * @param world world providing the map tile
     * @param location tile coordinates to inspect
     * @return {@code true} if the tile's track type is a station type
     */
    public static boolean isStationHere(UnmodifiableWorld world, IntPoint2D location) {
        TerrainTile tile = world.getTile(location);
        return tile.trackPiece().trackType().isStation();
    }

    /**
     * Finds a station owned by the player at the exact map location.
     *
     * @param world world containing stations
     * @param player owner whose stations are searched
     * @param location map coordinates to match
     * @return station identifier, or {@code null} if none is present
     */
    public static Integer getStationId(@NotNull UnmodifiableWorld world, @NotNull Player player, @NotNull IntPoint2D location) {
        // loop through all stations of a player to check if there is a station at the location
        for (Station station: world.getStations(player)) {
            if (location.equals(station.getLocation())) {
                return station.getId();
            }
        }
        return null;
    }

    /**
     * Finds the player's station at a location, provided the tile contains
     * track of a station type owned by that player.
     *
     * @param world world providing map and station data
     * @param player player whose station is sought
     * @param location map coordinates to inspect
     * @return station identifier, or {@code -1} if no matching station exists
     */
    public static int getStationIdAtLocation(UnmodifiableWorld world, Player player, IntPoint2D location) {
        TerrainTile tile = world.getTile(location);
        TrackPiece trackPiece = tile.trackPiece();

        if (trackPiece != null) {
            TrackType trackType = trackPiece.trackType();
            if (trackType.isStation() && trackPiece.playerId() == player.getId()) {

                for (Station station: world.getStations(player)) {
                    if (location.equals(station.getLocation())) {
                        return station.getId();
                    }
                }
            }
        }

        return -1;
        // Don't show terrain...
    }

    /**
     * Checks whether a station can be placed at a location: on the map, on existing connected
     * track, and not on another station.
     *
     * @param world world to check in
     * @param location where the station would be placed, or {@code null}
     * @return the reason why the station cannot be placed, or empty if it can
     */
    public static Optional<String> checkStationPlacement(@NotNull UnmodifiableWorld world, IntPoint2D location) {
        if (location == null || !world.boundsContain(location)) {
            return Optional.of("A station must be built on the map.");
        }
        TrackPiece trackPiece = world.getTile(location).trackPiece();
        if (trackPiece != null && trackPiece.trackType().isStation()) {
            return Optional.of("There is already a station here.");
        }
        if (trackPiece == null || trackPiece.trackConfiguration().get8bitTemplate() == 0) {
            return Optional.of("A station must be placed on existing connected track.");
        }
        return Optional.empty();
    }

    /**
     * Chooses the name of a new station: the name of the nearest city, made unique, or
     * "Central Station #id" if the world has no cities.
     *
     * @param world world containing the cities and existing stations
     * @param location location of the new station
     * @param stationId ID of the new station
     * @return the station name
     */
    public static String newStationName(@NotNull UnmodifiableWorld world, @NotNull IntPoint2D location, int stationId) {
        try {
            String cityName = CityUtils.findNearestCity(world, location);
            return createStationName(world, cityName);
        } catch (NoSuchElementException e) {
            return "Central Station #" + stationId;
        }
    }
}
