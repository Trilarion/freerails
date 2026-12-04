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

package freerails.move.automation;

import freerails.model.operations.OccupiedTracks;
import freerails.model.operations.TrainMovement;
import freerails.model.player.Player;
import freerails.model.simulation.Time;
import freerails.model.track.NoTrackException;
import freerails.model.train.Train;
import freerails.model.world.UnmodifiableWorld;
import freerails.move.Move;
import freerails.move.MoveReceiver;

import java.util.ArrayList;
import java.util.Collection;

/**
 * Moves the trains that are due and handles their stops at stations.
 */
public final class TrainDispatch {

    private TrainDispatch() {
    }

    /**
     * Creates the moves that advance every train whose update is due. Moving trains go first, so
     * that a moving train keeps moving rather than stop to let a waiting train start.
     *
     * @param world the world, which the move receiver updates with each move it applies
     * @param moveReceiver applies the generated moves
     */
    public static void advanceTrains(UnmodifiableWorld world, MoveReceiver moveReceiver) {
        Time currentTime = world.getClock().getCurrentTime();

        for (Player player : world.getPlayers()) {
            OccupiedTracks occupiedTracks = new OccupiedTracks(player, world);
            Collection<AdvanceTrainMoves> movingTrains = new ArrayList<>();
            Collection<AdvanceTrainMoves> stoppedTrains = new ArrayList<>();
            for (Train train : world.getTrains(player)) {
                AdvanceTrainMoves moveTrain = new AdvanceTrainMoves(train.getId(), player, occupiedTracks);
                if (TrainMovement.isUpdateDue(world, player, train.getId())) {
                    if (train.isMoving(currentTime)) {
                        movingTrains.add(moveTrain);
                    } else {
                        stoppedTrains.add(moveTrain);
                    }
                }
            }
            for (AdvanceTrainMoves trainMoves : movingTrains) {
                Move move;
                try {
                    move = trainMoves.createMove(world);
                } catch (NoTrackException e) {
                    continue; // The player removed the track; leave the train where it is.
                }
                moveReceiver.process(move);
            }
            for (AdvanceTrainMoves trainMoves : stoppedTrains) {
                Move move = trainMoves.createMove(world);
                moveReceiver.process(move);
            }
        }
    }
}
