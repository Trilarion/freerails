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

import freerails.model.cargo.UnmodifiableCargoBatchBundle;
import freerails.model.simulation.Time;
import freerails.model.player.Player;
import freerails.model.station.Station;
import freerails.model.map.TileTransition;
import freerails.model.track.NoTrackException;
import freerails.model.routing.FlatTrackExplorer;
import freerails.model.routing.TrackRouting;
import freerails.model.train.motion.ConstantAccelerationMotion;
import freerails.model.train.motion.Motion;
import freerails.model.train.motion.TrainMotion;
import freerails.model.train.schedule.TrainOrder;
import freerails.model.train.schedule.UnmodifiableSchedule;
import freerails.model.world.UnmodifiableWorld;
import freerails.util.geometry.IntPoint2D;
import freerails.model.map.TilePosition;
import freerails.model.map.PathOnTiles;
import freerails.model.train.motion.TrainState;
import freerails.model.train.Train;
import freerails.model.train.TrainConfiguration;
import org.tinylog.Logger;
import org.tinylog.TaggedLogger;

import java.util.ArrayList;
import java.util.List;

/**
 * Movement planning for trains: target station, next step and its speeds, initial placement,
 * stopping, and when a train needs its next update.
 */
public final class TrainMovement {

    private static final TaggedLogger logger = Logger.tag("TrainMovement");

    /** Prevents construction of this utility class. */
    private TrainMovement() {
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
     * Returns the next track transition of a train on its route to its target station.
     *
     * @param world world containing the train, its stations, and the track
     * @param player owner of the train
     * @param trainId train identifier
     * @return the next step from the end of the train's last motion
     */
    public static TileTransition nextStep(UnmodifiableWorld world, Player player, int trainId) {
        TilePosition currentPosition = world.getTrain(player, trainId).getLastMotion().getFinalPosition();
        IntPoint2D targetPoint = getTargetLocation(world, player, trainId);
        return TrackRouting.findNextStep(world, currentPosition, targetPoint);
    }

    /**
     * Calculates how a train's speed changes while it travels its next track segment, starting
     * at the speed at the end of its last motion.
     *
     * @param world world containing the train
     * @param player owner of the train
     * @param trainId train identifier
     * @param step the next track transition
     * @param detailedAcceleration {@code true} for the detailed acceleration-and-cruise profile,
     *                             {@code false} to move at the consist's top speed
     * @return the motion over the segment
     */
    public static Motion nextSegmentMotion(UnmodifiableWorld world, Player player, int trainId, TileTransition step,
                                           boolean detailedAcceleration) {
        Train train = world.getTrain(player, trainId);
        return TrainMotion.calculateMotionForNextSegment(step.getLength(), train.getLastMotion().getSpeedAtEnd(),
                train.getNumberOfWagons(), detailedAcceleration);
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
        TilePosition p = FlatTrackExplorer.getPossiblePositions(world, point)[0];

        List<TileTransition> tileTransitions = new ArrayList<>();
        int length = new TrainConfiguration(engineId, wagons).getLength();
        double distanceTravelled = 0;
        while (distanceTravelled < length) {
            try {
                p = FlatTrackExplorer.firstStep(world, p);
            } catch (NoTrackException e) {
                throw new IllegalArgumentException(e.getMessage(), e);
            }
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
        return new TrainMotion(path, path.steps(), new TrainConfiguration(engineId, wagons).getLength(), ConstantAccelerationMotion.STOPPED);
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
    private static PathOnTiles lengthenPath(UnmodifiableWorld world, PathOnTiles path, int currentTrainLength) {
        double pathDistance = path.getTotalDistance();
        double extraDistanceNeeded = currentTrainLength - pathDistance;

        List<TileTransition> tileTransitions = new ArrayList<>();
        IntPoint2D start = path.getStart();
        TileTransition firstTileTransition = path.getStep(0);
        TilePosition nextTilePosition = new TilePosition(start, firstTileTransition);

        while (extraDistanceNeeded > 0) {

            try {
                nextTilePosition = FlatTrackExplorer.firstStep(world, nextTilePosition);
            } catch (NoTrackException e) {
                throw new IllegalArgumentException(e.getMessage(), e);
            }
            TileTransition cameFrom = nextTilePosition.getFacingTo();
            tileTransitions.addFirst(cameFrom);
            extraDistanceNeeded -= cameFrom.getLength();
        }

        // Add existing tileTransitions
        for (int i = 0; i < path.steps(); i++) {
            TileTransition tileTransition = path.getStep(i);
            tileTransitions.add(tileTransition);
        }

        path = new PathOnTiles(nextTilePosition.getLocation(), tileTransitions);
        return path;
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
            List<Integer> spaceAvailable = TrainLoading.spaceAvailable(world, train.getCargoBatchBundle(), train.getConsist());
            Integer stationId = StationLookup.getStationId(world, player, train.getLocation(currentTime));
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
    private static boolean keepWaiting(UnmodifiableWorld world, Player player, int trainId) {
        Train train = world.getTrain(player, trainId);
        TrainMotion trainMotion = train.getLastMotion();
        Integer stationId = StationLookup.getStationId(world, player, trainMotion.getFinalPosition().getLocation());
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
