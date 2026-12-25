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
package freerails.move.automation;

import freerails.model.track.*;
import freerails.model.train.motion.*;

import freerails.util.geometry.IntPoint2D;
import freerails.model.world.UnmodifiableWorld;
import freerails.model.player.Player;
import freerails.model.map.TileTransition;
import freerails.model.train.*;
import freerails.model.map.TilePosition;
import freerails.model.operations.OccupiedTracks;
import freerails.model.operations.TrainStop;
import freerails.model.operations.TrainMovement;
import freerails.model.operations.StationLookup;
import freerails.move.train.AddTrainMotionMove;
import freerails.move.CompositeMove;
import freerails.move.Move;

import java.util.*;

/**
 * Creates the moves that advance a train along its route, including its stops at stations.
 * <p>
 * Only the server creates these moves, once per train and update. Creating a move updates the
 * {@link OccupiedTracks} it is given: a train that moves on is recorded there on its new path,
 * and one that has to wait for the track ahead as stopped. This is why the moves are not created by a {@link freerails.move.MoveGenerator}
 * that could run on the clients as well.
 */
public final class AdvanceTrainMoves {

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
     * Creates the train moves with constant speed motion.
     *
     * @param trainId the identifier of the train to advance
     * @param player the player who owns or performs the operation
     * @param occupiedTracks the track sections currently occupied by trains
     */
    public AdvanceTrainMoves(int trainId, Player player, OccupiedTracks occupiedTracks) {
        this(trainId, player, occupiedTracks, MotionFidelity.CONSTANT_SPEED);
    }

    /**
     * Creates the train moves with an explicit motion fidelity.
     *
     * @param trainId train identifier
     * @param player train owner
     * @param occupiedTracks the track sections currently occupied by trains
     * @param motionFidelity speed profile to use while moving
     */
    public AdvanceTrainMoves(int trainId, Player player, OccupiedTracks occupiedTracks, MotionFidelity motionFidelity) {
        this.trainId = trainId;
        this.player = player;
        this.occupiedTracks = occupiedTracks;
        this.motionFidelity = Objects.requireNonNull(motionFidelity);
    }

    /**
     * Creates the move that advances the train along its route.
     *
     * @param world the game world used by this operation
     * @return the move that advances the train along its route
     */
    public Move createMove(UnmodifiableWorld world) {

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
                TrainStopMoves stopsHandler = new TrainStopMoves(trainId, player, world);
                TilePosition tilePosition = trainMotion.getFinalPosition();
                IntPoint2D location = tilePosition.getLocation();
                boolean atStation = StationLookup.getStationId(world, player, location) != null;

                TrainMotion nextMotion;
                if (atStation) {
                    // We have just arrived at a station.
                    stopsHandler.arrivesAtPoint(location);

                    nextMotion = TrainMovement.stopMotion(world, trainMotion,
                            stopsHandler.getResultingTrainConfiguration().getLength(),
                            TrainStop.STOP_DURATION, stopsHandler.isWaitingForFullLoad());

                    // Stop at the station and apply the stop's cargo and consist changes.
                    List<Move> moves = new ArrayList<>();
                    moves.add(new AddTrainMotionMove(player, trainId, nextMotion));
                    moves.addAll(stopsHandler.getMoves());
                    return CompositeMove.of(moves);
                }
                return moveTrain(world, occupiedTracks);
            }
            case WAITING_FOR_FULL_LOAD: {
                TrainStopMoves stopsHandler = new TrainStopMoves(trainId, player, world);

                boolean waitingForfullLoad = stopsHandler.refreshWaitingForFullLoad();
                List<Move> cargoMoves = stopsHandler.getMoves();
                // A train that became longer stops with its new length in this update and
                // continues in the next one, so it gets only one motion per update.
                if (!waitingForfullLoad && !TrainStopMoves.changesMotion(cargoMoves)) {
                    List<Move> moves = new ArrayList<>();
                    moves.add(moveTrain(world, occupiedTracks));
                    moves.addAll(cargoMoves);
                    return CompositeMove.of(moves);
                }
                // The train keeps waiting, or it stops for this update with its new length. A train that
                // has stopped waiting always has a motion change here. A waiting train needs no timed
                // wait: TrainMovement.isUpdateDue wakes it only when cargo or orders change. Such a
                // wake-up always changes the train, so no moves means isUpdateDue and the cargo transfer
                // disagree, and the train would be woken on every update without effect.
                if (cargoMoves.isEmpty()) {
                    throw new IllegalStateException("Train " + trainId
                            + " waiting for a full load was updated, but nothing changed.");
                }
                return CompositeMove.of(cargoMoves);
            }
            default:
                throw new UnsupportedOperationException(trainState.toString());
        }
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
        TileTransition nextVector = TrainMovement.nextStep(world, player, trainId);

        TrainMotion motion = world.getTrain(player, trainId).getLastMotion();
        TilePosition tilePosition = motion.getFinalPosition();
        TrackSection desiredTrackSection = new TrackSection(nextVector, tilePosition.getLocation());

        if (occupiedTracks.isFull(world, desiredTrackSection)) {
            // We need to wait for the track ahead to clear.
            occupiedTracks.stopTrain(player, trainId);
            return new AddTrainMotionMove(player, trainId, motion.stopAtEnd());
        }
        boolean detailedAcceleration = motionFidelity == MotionFidelity.DETAILED_ACCELERATION;
        Motion speeds = TrainMovement.nextSegmentMotion(world, player, trainId, nextVector, detailedAcceleration);
        TrainMotion nextMotion = motion.continueWith(nextVector, speeds);
        occupiedTracks.moveTrain(player, trainId, nextMotion.getPath());
        return new AddTrainMotionMove(player, trainId, nextMotion);
    }
}
