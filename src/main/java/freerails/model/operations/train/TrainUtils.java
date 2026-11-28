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

package freerails.model.operations.train;

import freerails.model.ModelConstants;
import freerails.model.operations.cargo.UnmodifiableCargoBatchBundle;
import freerails.model.simulation.Time;
import freerails.model.player.Player;
import freerails.model.operations.station.Station;
import freerails.model.operations.station.StationUtils;
import freerails.model.terrain.TileTransition;
import freerails.model.track.NoTrackException;
import freerails.model.track.explorer.FlatTrackExplorer;
import freerails.model.operations.train.motion.CompositeMotion;
import freerails.model.operations.train.motion.ConstantAccelerationMotion;
import freerails.model.operations.train.motion.Motion;
import freerails.model.operations.train.motion.TrainMotion;
import freerails.model.operations.train.schedule.TrainOrder;
import freerails.model.operations.train.schedule.UnmodifiableSchedule;
import freerails.model.world.UnmodifiableWorld;
import freerails.util.IntPoint2D;
import org.tinylog.Logger;
import org.tinylog.TaggedLogger;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;

/** Utility operations for train capacity, placement, routing, and updates. */
public final class TrainUtils {

    private static final TaggedLogger logger = Logger.tag("TrainUtils");


    /** Prevents construction of this utility class. */
    private TrainUtils() {
    }

    /**
     * @param world world providing cargo definitions and wagon capacities
     * @param cargoBatchBundle cargo already carried
     * @param consist wagon type identifiers
     * @return available capacity for each cargo type, indexed by world cargo index
     */
    public static List<Integer> spaceAvailable2(UnmodifiableWorld world, UnmodifiableCargoBatchBundle cargoBatchBundle, List<Integer> consist) {
        // This array will store the amount of space available on the train for each cargo type.
        final int NUM_CARGO_TYPES = world.getCargos().size();
        Integer[] spaceAvailable = new Integer[NUM_CARGO_TYPES];
        Arrays.fill(spaceAvailable, 0);

        // First calculate the train's total capacity.
        for (Integer aConsist : consist) {
            int cargoIndex = world.getCargoIndex(aConsist);
            spaceAvailable[cargoIndex] += ModelConstants.UNITS_OF_CARGO_PER_WAGON;
        }

        for (int cargoIndex = 0; cargoIndex < NUM_CARGO_TYPES; cargoIndex++) {
            int cargoId = world.getCargoAtIndex(cargoIndex).getId();
            spaceAvailable[cargoIndex] -= cargoBatchBundle.getAmountOfType(cargoId);
        }
        return new ArrayList<>(Arrays.asList(spaceAvailable));
    }

    /**
     * @param world world containing the train and stations
     * @param player owner of the train
     * @param trainId train identifier
     * @return the target station location, or {@link IntPoint2D#ZERO} if no station is scheduled
     */
    public static IntPoint2D getTargetLocation(UnmodifiableWorld world, Player player, int trainId) {
        Train train = world.getTrain(player, trainId);
        UnmodifiableSchedule schedule = train.getSchedule();
        int stationId = schedule.getNextStationId();

        if (-1 == stationId) {
            // There are no stations on the schedule.
            return IntPoint2D.ZERO;
        }

        Station station = world.getStation(player, stationId);
        return station.getLocation();
    }

    /**
     * Calculates the length of an engine and its wagons.
     *
     * @param engineId engine type identifier
     * @param wagons wagon type identifiers
     * @return train length in map-distance units
     */
    public static int calculateTrainLength(int engineId, List<Integer> wagons) {
        return new TrainConfiguration(engineId, wagons).getLength();
    }

    /**
     * Calculates the motion profile for a train advancing one track segment.
     *
     * @param segmentLength distance of the next track segment in model units
     * @param currentSpeed train speed at the start of the segment
     * @param wagonCount number of wagons in the consist
     * @param detailedAcceleration whether to model acceleration and cruise for the segment
     * @return the motion profile for the next segment
     */
    public static Motion calculateMotionForNextSegment(double segmentLength, double currentSpeed, int wagonCount,
            boolean detailedAcceleration) {
        double topSpeed = ModelConstants.MODEL_UNITS_PER_TILE / 3.0d / (wagonCount + 1);

        if (!detailedAcceleration) {
            return ConstantAccelerationMotion.fromSpeedAccelerationDistance(topSpeed, 0, segmentLength);
        }

        double acceleration = ModelConstants.MODEL_UNITS_PER_TILE / 60.0d / (wagonCount + 1);
        Motion newSpeeds;
        if (currentSpeed < topSpeed) {
            double t = (topSpeed - currentSpeed) / acceleration;
            Motion accelerate = ConstantAccelerationMotion.fromSpeedAccelerationTime(currentSpeed, acceleration, t);
            t = segmentLength / topSpeed + 1;
            Motion cruise = ConstantAccelerationMotion.fromSpeedAccelerationTime(topSpeed, 0, t);
            newSpeeds = new CompositeMotion(accelerate, cruise);
        } else {
            double t = segmentLength / topSpeed + 1;
            newSpeeds = ConstantAccelerationMotion.fromSpeedAccelerationTime(topSpeed, 0, t);
        }

        return newSpeeds;
    }

    /**
     * After creation.
     *
     * @param world world used to inspect track
     * @param point initial tile coordinates
     * @param engineId engine type identifier
     * @param wagons wagon type identifiers
     * @return path long enough to place the complete train
     * @throws IllegalArgumentException if no track is available at the selected position
     */
    public static PathOnTiles initPositionTrainGetPath(UnmodifiableWorld world, IntPoint2D point, int engineId, List<Integer> wagons) {
        PositionOnTrack[] pp = FlatTrackExplorer.getPossiblePositions(world, point);
        FlatTrackExplorer fte;
        try {
            fte = new FlatTrackExplorer(world, pp[0]);
        } catch (NoTrackException e) {
            throw new IllegalArgumentException(e.getMessage(), e);
        }

        List<TileTransition> tileTransitions = new ArrayList<>();
        int length = calculateTrainLength(engineId, wagons);
        double distanceTravelled = 0;
        PositionOnTrack p = new PositionOnTrack();
        while (distanceTravelled < length) {
            fte.nextEdge();
            fte.moveForward();
            p.setValuesFromInt(fte.getPosition());
            TileTransition v = p.getComingFrom();
            distanceTravelled += v.getLength();
            tileTransitions.add(v);
        }
        return new PathOnTiles(point, tileTransitions);
    }

    /**
     * Creates a stopped motion representing the train at its initial placement.
     *
     * @param path path containing the train
     * @param engineId engine type identifier
     * @param wagons wagon type identifiers
     * @return initial stopped train motion
     */
    public static TrainMotion initPositionTrainGetMotion(PathOnTiles path, int engineId, List<Integer> wagons) {
        return new TrainMotion(path, path.steps(), calculateTrainLength(engineId, wagons), ConstantAccelerationMotion.STOPPED);
    }

    /**
     * Extends the rear of a train path until it covers the requested train length.
     *
     * @param world world used to follow connected track
     * @param path current path
     * @param currentTrainLength required length in map-distance units
     * @return path extended at its start to provide the required length
     * @throws IllegalArgumentException if no connected track is available to extend the path
     */
    public static PathOnTiles lengthenPath(UnmodifiableWorld world, PathOnTiles path, int currentTrainLength) {
        double pathDistance = path.getTotalDistance();
        double extraDistanceNeeded = currentTrainLength - pathDistance;

        List<TileTransition> tileTransitions = new ArrayList<>();
        IntPoint2D start = path.getStart();
        TileTransition firstTileTransition = path.getStep(0);
        PositionOnTrack nextPositionOnTrack = new PositionOnTrack(start, firstTileTransition);

        while (extraDistanceNeeded > 0) {

            FlatTrackExplorer flatTrackExplorer;
            try {
                flatTrackExplorer = new FlatTrackExplorer(world, nextPositionOnTrack);
            } catch (NoTrackException e) {
                throw new IllegalArgumentException(e.getMessage(), e);
            }
            flatTrackExplorer.nextEdge();
            nextPositionOnTrack.setValuesFromInt(flatTrackExplorer.getVertexConnectedByEdge());
            TileTransition cameFrom = nextPositionOnTrack.getFacingTo();
            tileTransitions.addFirst(cameFrom);
            extraDistanceNeeded -= cameFrom.getLength();
        }

        // Add existing tileTransitions
        for (int i = 0; i < path.steps(); i++) {
            TileTransition tileTransition = path.getStep(i);
            tileTransitions.add(tileTransition);
        }

        path = new PathOnTiles(nextPositionOnTrack.getLocation(), tileTransitions);
        return path;
    }

    /**
     * Returns whether all wagon capacity is occupied.
     *
     * @param world world containing cargo and train data
     * @param player train owner
     * @param trainId train identifier
     * @return {@code true} if no cargo type has remaining capacity
     */
    public static boolean isTrainFull(UnmodifiableWorld world, Player player, int trainId) {
        Train train = world.getTrain(player, trainId);
        return isTrainFull(world, train.getCargoBatchBundle(), train.getConsist());
    }

    /**
     * Returns whether the supplied train state has no remaining cargo capacity.
     *
     * @param world world providing cargo definitions
     * @param cargoBatchBundle cargo already carried
     * @param consist wagon type identifiers in the prospective consist
     * @return {@code true} if no cargo type has remaining capacity
     */
    public static boolean isTrainFull(UnmodifiableWorld world,
                                      UnmodifiableCargoBatchBundle cargoBatchBundle,
                                      List<Integer> consist) {
        List<Integer> spaceAvailable = spaceAvailable2(world, cargoBatchBundle, consist);
        return spaceAvailable.stream().noneMatch(space -> space > 0);
    }

    /**
     * Returns whether the train is not full and its current order requests waiting for a full load.
     *
     * @param world world containing the train
     * @param player train owner
     * @param trainId train identifier
     * @return {@code true} when the train is waiting for full loading
     */
    public static boolean isWaitingForFullLoad(UnmodifiableWorld world, Player player, int trainId) {
        Train train = world.getTrain(player, trainId);
        return isWaitingForFullLoad(world, train.getSchedule(), train.getCargoBatchBundle(), train.getConsist());
    }

    /**
     * Returns whether the supplied prospective train state requests a full load
     * and still has unused capacity.
     *
     * @param world world providing cargo definitions
     * @param schedule train schedule
     * @param cargoBatchBundle cargo already carried
     * @param consist wagon type identifiers in the prospective consist
     * @return {@code true} when the current order requests waiting for full loading
     */
    public static boolean isWaitingForFullLoad(UnmodifiableWorld world, UnmodifiableSchedule schedule,
                                               UnmodifiableCargoBatchBundle cargoBatchBundle,
                                               List<Integer> consist) {
        int orderToGoto = schedule.getCurrentOrderIndex();
        if (orderToGoto < 0) {
            return false;
        }
        TrainOrder order = schedule.getOrder(orderToGoto);
        return !isTrainFull(world, cargoBatchBundle, consist) && order.isWaitUntilFull();
    }

    /**
     * Determines whether the train should receive another activity update.
     *
     * @param world current world state
     * @param player train owner
     * @param trainId train identifier
     * @return {@code true} if cargo availability or activity completion calls for an update
     * @throws IllegalStateException if a train waiting for cargo is not at a station
     */
    public static boolean isUpdateDue(UnmodifiableWorld world, Player player, int trainId) {
        Time currentTime = world.getClock().getCurrentTime();
        Train train = world.getTrain(player, trainId);
        TrainMotion trainMotion = train.getLastMotion();
        double finishTime = trainMotion.getStartTime() + trainMotion.getDuration();
        TrainState trainState = trainMotion.getTrainState();

        if (trainState == TrainState.WAITING_FOR_FULL_LOAD) {
            // Check whether there is any cargo that can be added to the train.
            // determine the space available on the train measured in cargo units.
            List<Integer> spaceAvailable = spaceAvailable2(world, train.getCargoBatchBundle(), train.getConsist());
            Integer stationId = StationUtils.getStationId(world, player, train.getLocation(currentTime));
            if (stationId == null) throw new IllegalStateException();

            Station station = world.getStation(player, stationId);
            UnmodifiableCargoBatchBundle cargoBatchBundle = station.getCargoBatchBundle();

            for (int cargoIndex = 0; cargoIndex < spaceAvailable.size(); cargoIndex++) {
                int space = spaceAvailable.get(cargoIndex);
                int cargoId = world.getCargoAtIndex(cargoIndex).getId();
                int atStation = cargoBatchBundle.getAmountOfType(cargoId);
                if (space * atStation > 0) {
                    logger.debug("There is cargo to transfer!");
                    return true;
                }
            }
            return !keepWaiting(world, player, trainId);
        }

        return Math.floor(finishTime) <= (double) currentTime.ticks();
    }

    /**
     * Returns true if all the following hold.
     * <ol>
     * <li>The train is waiting for a full load at some station X.</li>
     * <li>The current train order tells the train to goto station X.</li>
     * <li>The current train order tells the train to wait for a full load.</li>
     * <li>The current train order specifies a consist that matches the train's current consist.</li>
     * </ol>
     *
     * @param world current world state
     * @param player train owner
     * @param trainId train identifier
     * @return {@code true} while the current full-load order remains applicable
     */
    public static boolean keepWaiting(UnmodifiableWorld world, Player player, int trainId) {
        Train train = world.getTrain(player, trainId);
        TrainMotion trainMotion = train.getLastMotion();
        Integer stationId = StationUtils.getStationId(world, player, trainMotion.getFinalPosition().getLocation());
        if (stationId == null) return false;
        TrainState trainState = trainMotion.getTrainState();
        if (trainState != TrainState.WAITING_FOR_FULL_LOAD) return false;
        UnmodifiableSchedule schedule = train.getSchedule();
        TrainOrder order = schedule.getOrder(schedule.getCurrentOrderIndex());
        if (order.getStationId() != stationId) return false;
        if (!order.isWaitUntilFull()) return false;
        return order.hasSpecifiedConsist()
                && order.getConsist().equals(train.getConsist());
    }

    /**
     * Tests whether a train has at most {@link ModelConstants#MAX_NUMBER_OF_WAGONS} wagons.
     *
     * @param wagonTypes the train's wagons, one element per wagon
     * @return {@code true} if the number of wagons is allowed
     */
    public static boolean hasAllowedNumberOfWagons(Collection<?> wagonTypes) {
        return wagonTypes.size() <= ModelConstants.MAX_NUMBER_OF_WAGONS;
    }

    /**
     * Tests whether another wagon can be added to a train without exceeding
     * {@link ModelConstants#MAX_NUMBER_OF_WAGONS}.
     *
     * @param wagonTypes the train's wagons, one element per wagon
     * @return {@code true} if one more wagon is allowed
     */
    public static boolean canAddWagon(Collection<?> wagonTypes) {
        return wagonTypes.size() < ModelConstants.MAX_NUMBER_OF_WAGONS;
    }

    /**
     * Creates the motion of a train that stands at a station, lengthening the path the train
     * occupies if the train has become longer.
     *
     * @param world world containing the track
     * @param lastMotion the train's motion so far
     * @param trainLength the train's length now
     * @param duration how long the train stands
     * @param waitingForFullLoad whether the train waits for a full load
     * @return the standing motion
     */
    public static TrainMotion stopMotion(UnmodifiableWorld world, TrainMotion lastMotion, int trainLength,
                                         double duration, boolean waitingForFullLoad) {
        PathOnTiles path = lastMotion.getPath();
        if (lastMotion.getTrainLength() < trainLength) {
            path = lengthenPath(world, path, trainLength);
        }
        TrainState state = waitingForFullLoad ? TrainState.WAITING_FOR_FULL_LOAD : TrainState.STOPPED_AT_STATION;
        return new TrainMotion(path, trainLength, duration, state);
    }
}
