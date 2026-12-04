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

import freerails.model.train.TrainConfiguration;
import freerails.model.operations.TrainStop;
import freerails.model.player.Player;
import freerails.model.world.UnmodifiableWorld;
import freerails.move.train.AddTrainMotionMove;
import freerails.move.Move;
import freerails.move.MoveStatus;
import freerails.move.train.UpdateTrainMove;
import freerails.util.geometry.IntPoint2D;

import java.util.ArrayList;
import java.util.List;

/**
 * Plans train stop changes against a read-only world without applying moves. The decisions are
 * made by {@link TrainStop}; this class turns its changes into moves and checks that each move
 * can be applied.
 */
class TrainStopMoves {

    private final Player player;
    private final int trainId;
    private final UnmodifiableWorld world;
    private final TrainStop trainStop;

    /**
     * @param id the identifier of the train to inspect
     * @param player the player who owns or performs the operation
     * @param unmodifiableWorld the read-only game world used to inspect the train and its stops
     */
    public TrainStopMoves(int id, Player player, UnmodifiableWorld unmodifiableWorld) {
        trainId = id;
        this.player = player;
        world = unmodifiableWorld;
        trainStop = new TrainStop(id, player, unmodifiableWorld);
    }

    /**
     * Handles the train arriving at a location; see {@link TrainStop#arrivesAtPoint}.
     *
     * @param location the location the train arrives at
     */
    public void arrivesAtPoint(IntPoint2D location) {
        trainStop.arrivesAtPoint(location);
    }

    /**
     * Returns the moves planned since the last call and forgets them.
     *
     * @return the moves, in the order to apply them
     * @throws IllegalStateException if a planned move cannot be applied to the world
     */
    public List<Move> getMoves() {
        List<Move> moves = new ArrayList<>();
        for (TrainStop.Change change : trainStop.takeChanges()) {
            Move move = toMove(change);
            if (move != null) {
                MoveStatus status = move.applicable(world);
                if (!status.isSuccess()) {
                    throw new IllegalStateException(status.getMessage());
                }
                moves.add(move);
            }
        }
        return moves;
    }

    /**
     * Tells whether the moves of a train stop add a motion to the train. Such a stop motion is
     * the train's motion for this update, so no other motion may be added to it.
     *
     * @param moves the moves returned by {@link #getMoves()}
     * @return {@code true} if one of the moves adds a motion
     */
    static boolean changesMotion(List<Move> moves) {
        return moves.stream().anyMatch(AddTrainMotionMove.class::isInstance);
    }

    /**
     * Returns the train's wagons after the planned changes.
     *
     * @return the resulting configuration
     */
    public TrainConfiguration getResultingTrainConfiguration() {
        return trainStop.getResultingTrainConfiguration();
    }

    /**
     * Tells whether the train waits for a full load after the planned changes.
     *
     * @return {@code true} if the train waits
     */
    public boolean isWaitingForFullLoad() {
        return trainStop.isWaitingForFullLoad();
    }

    /**
     * Decides again for a train that waits for a full load; see
     * {@link TrainStop#refreshWaitingForFullLoad}.
     *
     * @return {@code true} if the train keeps waiting
     */
    public boolean refreshWaitingForFullLoad() {
        return trainStop.refreshWaitingForFullLoad();
    }

    /**
     * Creates the move of a train stop change.
     *
     * @param change the change
     * @return the move, or {@code null} if the change needs none
     */
    private Move toMove(TrainStop.Change change) {
        return switch (change) {
            case TrainStop.ConsistChange consist ->
                    new UpdateTrainMove(player, trainId, null, consist.wagonTypes(), null);
            case TrainStop.ScheduleChange schedule ->
                    new UpdateTrainMove(player, trainId, null, null, schedule.schedule());
            case TrainStop.MotionChange motion -> new AddTrainMotionMove(player, trainId, motion.motion());
            case TrainStop.CargoTransfer transfer -> new CargoTransferMoves(trainId,
                    transfer.stationId(), world, player, transfer.waiting(), transfer.autoConsist(),
                    transfer.trainCargoBefore(), transfer.plan()).createMove();
        };
    }
}
