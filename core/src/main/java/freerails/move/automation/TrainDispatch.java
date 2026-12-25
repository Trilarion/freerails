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
import java.util.Collections;
import java.util.List;

/**
 * Moves the trains that are due and handles their stops at stations.
 */
public final class TrainDispatch {

    private TrainDispatch() {
    }

    /**
     * Creates the moves that advance every train whose update is due. The trains of all players
     * contend for the track. Trains with priority go first. Among them and among the others, the
     * moving trains go first, so that a moving train keeps moving rather than stop to let a
     * waiting train start.
     *
     * @param world the world, which the move receiver updates with each move it applies
     * @param moveReceiver applies the generated moves
     */
    public static void advanceTrains(UnmodifiableWorld world, MoveReceiver moveReceiver) {
        Time currentTime = world.getClock().getCurrentTime();
        OccupiedTracks occupiedTracks = new OccupiedTracks(world);
        // By rank, the trains that go first at the start.
        List<List<AdvanceTrainMoves>> dueTrains = List.of(new ArrayList<>(), new ArrayList<>(), new ArrayList<>(),
                new ArrayList<>());

        for (Player player : inTurn(List.copyOf(world.getPlayers()), currentTime.ticks())) {
            for (Train train : world.getTrains(player)) {
                if (TrainMovement.isUpdateDue(world, player, train.getId())) {
                    int rank = (train.getSchedule().isPriority() ? 0 : 2) + (train.isMoving(currentTime) ? 0 : 1);
                    dueTrains.get(rank).add(new AdvanceTrainMoves(train.getId(), player, occupiedTracks));
                }
            }
        }
        for (AdvanceTrainMoves trainMoves : dueTrains.stream().flatMap(List::stream).toList()) {
            Move move;
            try {
                move = trainMoves.createMove(world);
            } catch (NoTrackException e) {
                continue; // The track was removed; leave the train where it is.
            }
            moveReceiver.process(move);
        }
    }

    /**
     * Returns the players in the order in which their trains go in a tick. Everyone comes first
     * equally often, and of any two players each comes before the other in every second tick.
     *
     * @param players the players
     * @param ticks the current time
     * @return the players in their order for this tick
     */
    static List<Player> inTurn(List<Player> players, long ticks) {
        List<Player> order = new ArrayList<>(players);
        if (!order.isEmpty()) {
            Collections.rotate(order, (int) (ticks / 2 % order.size()));
        }
        if (ticks % 2 == 1) {
            Collections.reverse(order);
        }
        return order;
    }
}
