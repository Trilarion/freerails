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

/*
 *
 */
package freerails.move.generator;

import freerails.model.track.*;
import freerails.model.train.motion.*;
import freerails.move.*;

import freerails.util.geometry.IntPoint2D;
import freerails.model.world.UnmodifiableWorld;
import freerails.model.player.Player;
import freerails.model.map.TileTransition;
import freerails.model.train.*;
import freerails.model.map.PositionOnTrack;
import freerails.model.routing.TrackRouting;
import freerails.model.operations.OccupiedTracks;
import freerails.model.operations.TrainStop;
import freerails.model.operations.TrainMovement;
import freerails.model.operations.StationLookup;

import java.io.Serial;
import java.util.*;

/**
 * Generates moves for changes in train position and stops at stations.
 */
public class MoveTrainMoveGenerator implements MoveGenerator {

    @Serial
    private static final long serialVersionUID = 1L;
    private final Player player;
    private final int trainId;
    private final OccupiedTracks occupiedTracks;
    private final MotionFidelity motionFidelity;

    /** Selects how train speed changes while a train advances one track segment. */
    public enum MotionFidelity {
        /** Moves at the consist's configured top speed for each segment. */
        CONSTANT_SPEED,
        /** Uses the detailed acceleration-and-cruise profile. */
        DETAILED_ACCELERATION
    }

    /**
     * @param trainId the identifier of the train to advance
     * @param player the player who owns or performs the operation
     * @param occupiedTracks the track sections currently occupied by trains
     */
    public MoveTrainMoveGenerator(int trainId, Player player, OccupiedTracks occupiedTracks) {
        this(trainId, player, occupiedTracks, MotionFidelity.CONSTANT_SPEED);
    }

    /**
     * Creates a train move generator with an explicit motion fidelity.
     *
     * @param trainId train identifier
     * @param player train owner
     * @param occupiedTracks track occupancy for this player
     * @param motionFidelity speed profile to use while moving
     */
    public MoveTrainMoveGenerator(int trainId, Player player, OccupiedTracks occupiedTracks, MotionFidelity motionFidelity) {
        this.trainId = trainId;
        this.player = player;
        this.occupiedTracks = occupiedTracks;
        this.motionFidelity = Objects.requireNonNull(motionFidelity);
    }

    /**
     * Returns whether this object is equal to the specified object.
     *
     * @param obj the object to compare with this object
     * @return true if this object is equal to the specified object, otherwise false
     */
    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof MoveTrainMoveGenerator moveTrainPreMove)) return false;

        if (trainId != moveTrainPreMove.trainId) return false;
        return player.equals(moveTrainPreMove.player)
                && getMotionFidelity() == moveTrainPreMove.getMotionFidelity();
    }

    /**
     * @param world the game world used by this operation
     * @return the move that advances the train along its route
     */
    @Override
    public Move generate(UnmodifiableWorld world) {

        // Check that we can generate a move.
        if (!TrainMovement.isUpdateDue(world, player, trainId)) {
            throw new IllegalStateException();
        }

        Train train = world.getTrain(player, trainId);
        TrainMotion trainMotion = train.getLastMotion();

        TrainState trainState = trainMotion.getTrainState();

        switch (trainState) {
            case STOPPED_AT_STATION:
                return moveTrain(world, occupiedTracks);
            case READY: {
                // Are we at a station?
                TrainStopsHandler stopsHandler = new TrainStopsHandler(trainId, player, world);
                PositionOnTrack positionOnTrack = trainMotion.getFinalPosition();
                IntPoint2D location = positionOnTrack.getLocation();
                boolean atStation = StationLookup.getStationId(world, player, location) != null;

                TrainMotion nextMotion;
                if (atStation) {
                    // We have just arrived at a station.
                    stopsHandler.arrivesAtPoint(location);

                    nextMotion = TrainMovement.stopMotion(world, trainMotion,
                            stopsHandler.getResultingTrainConfiguration().getLength(),
                            TrainStop.STOP_DURATION, stopsHandler.isWaitingForFullLoad());

                    // Stop at the station and apply the stop's cargo and consist changes.
                    List<Move> moves = new LinkedList<>();
                    moves.add(new AddTrainMotionMove(player, trainId, nextMotion));
                    moves.addAll(stopsHandler.getMoves());
                    return new CompositeMove(moves);
                }
                return moveTrain(world, occupiedTracks);
            }
            case WAITING_FOR_FULL_LOAD: {
                TrainStopsHandler stopsHandler = new TrainStopsHandler(trainId, player, world);

                boolean waitingForfullLoad = stopsHandler.refreshWaitingForFullLoad();
                List<Move> cargoMoves = stopsHandler.getMoves();
                if (!waitingForfullLoad) {
                    List<Move> moves = new ArrayList<>();
                    moves.add(moveTrain(world, occupiedTracks));
                    moves.addAll(cargoMoves);
                    return new CompositeMove(moves);
                }
                // No timed wait needed: TrainMovement.isUpdateDue wakes a waiting train only when cargo or orders change.
                return new CompositeMove(cargoMoves);
            }
            default:
                throw new UnsupportedOperationException(trainState.toString());
        }
    }

    /**
     * Returns a hash code for this object.
     *
     * @return the hash code for this object
     */
    @Override
    public int hashCode() {
        int result;
        result = trainId;
        result = 29 * result + player.hashCode();
        result = 29 * result + getMotionFidelity().hashCode();
        return result;
    }

    /**
     * Creates the move that advances the train along its next track section.
     *
     * @param world the world whose state is used or updated
     * @param occupiedTracks the occupied tracks
     * @return the move train
     */
    private Move moveTrain(UnmodifiableWorld world, OccupiedTracks occupiedTracks) {
        // Find the next vector.
        TileTransition nextVector = nextStep(world);

        TrainMotion motion = world.getTrain(player, trainId).getLastMotion();
        PositionOnTrack positionOnTrack = motion.getFinalPosition();
        TrackSection desiredTrackSection = new TrackSection(nextVector, positionOnTrack.getLocation());

        if (occupiedTracks.isFull(world, desiredTrackSection)) {
            // We need to wait for the track ahead to clear.
            occupiedTracks.stopTrain(trainId);
            return new AddTrainMotionMove(player, trainId, motion.stopAtEnd());
        }
        return new AddTrainMotionMove(player, trainId, motion.continueWith(nextVector, nextSpeeds(world, nextVector)));
    }

    /**
     * Calculates the train speeds for its next movement activity.
     *
     * @param world the world whose state is used or updated
     * @param tileTransition the tile transition
     * @return the next speeds
     */
    public Motion nextSpeeds(UnmodifiableWorld world, TileTransition tileTransition) {
        TrainMotion lastMotion = world.getTrain(player, trainId).getLastMotion();

        int wagons = world.getTrain(player, trainId).getNumberOfWagons();
        boolean detailedAcceleration = getMotionFidelity() == MotionFidelity.DETAILED_ACCELERATION;
        return TrainMotion.calculateMotionForNextSegment(tileTransition.getLength(), lastMotion.getSpeedAtEnd(), wagons,
                detailedAcceleration);
    }

    /**
     * Returns the motion fidelity.
     *
     * @return the motion fidelity
     */
    private MotionFidelity getMotionFidelity() {
        // A missing field in generators serialized by older versions means the default mode.
        return motionFidelity == null ? MotionFidelity.CONSTANT_SPEED : motionFidelity;
    }

    /**
     * Returns the next track transition along the train route.
     *
     * @param world the world whose state is used or updated
     * @return the next step
     */
    public TileTransition nextStep(UnmodifiableWorld world) {
        // Find current position.
        TrainMotion currentMotion = world.getTrain(player, trainId).getLastMotion();
        PositionOnTrack currentPosition = currentMotion.getFinalPosition();
        // Find targets
        IntPoint2D targetPoint = TrainMovement.getTargetLocation(world, player, trainId);
        return TrackRouting.findNextStep(world, currentPosition, targetPoint);
    }

}
