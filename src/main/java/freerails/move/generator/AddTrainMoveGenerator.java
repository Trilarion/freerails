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

import freerails.model.economy.transaction.Transaction;
import freerails.model.train.motion.TrainMotion;
import freerails.model.train.schedule.UnmodifiableSchedule;

import freerails.util.geometry.IntPoint2D;
import freerails.model.world.UnmodifiableWorld;
import freerails.model.economy.transaction.ItemTransaction;
import freerails.model.economy.Money;
import freerails.model.economy.transaction.TransactionCategory;
import freerails.model.player.Player;
import freerails.model.train.*;
import freerails.model.map.PathOnTiles;
import freerails.model.operations.TrainMovement;
import freerails.move.train.AddTrainMove;
import freerails.move.finance.AddTransactionMove;
import freerails.move.CompositeMove;
import freerails.move.Move;
import freerails.move.MoveGenerator;

import java.util.Objects;
import java.io.Serial;
import java.util.List;

/**
 * Creates a move that adds a train with the selected engine, wagons, and schedule.
 */
public class AddTrainMoveGenerator implements MoveGenerator {

    @Serial
    private static final long serialVersionUID = 1L;
    private final int engineId;
    private final List<Integer> wagons;
    private final IntPoint2D point;
    private final Player player;
    private final UnmodifiableSchedule schedule;

    /**
     * Creates a generator for adding a train with the specified consist and schedule.
     *
     * @param engineId the identifier of the engine for the new train
     * @param wagons the wagon type identifiers for the new train
     * @param p the location at which to build the train
     * @param player the player who owns or performs the operation
     * @param schedule the stop schedule for the new train
     */
    public AddTrainMoveGenerator(int engineId, List<Integer> wagons, IntPoint2D p, Player player, UnmodifiableSchedule schedule) {
        this.engineId = engineId;
        this.wagons = Objects.requireNonNull(wagons);
        point = Objects.requireNonNull(p);
        this.player = Objects.requireNonNull(player);
        this.schedule = Objects.requireNonNull(schedule);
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
        if (!(obj instanceof AddTrainMoveGenerator addTrainPreMove)) return false;

        if (engineId != addTrainPreMove.engineId) return false;
        if (!point.equals(addTrainPreMove.point)) return false;
        if (!player.equals(addTrainPreMove.player)) return false;
        if (!schedule.equals(addTrainPreMove.schedule)) return false;
        return wagons.equals(addTrainPreMove.wagons);
    }

    /**
     * Returns a hash code for this object.
     *
     * @return the hash code for this object
     */
    @Override
    public int hashCode() {
        int result;
        result = engineId;
        result = 29 * result + point.hashCode();
        result = 29 * result + player.hashCode();
        result = 29 * result + schedule.hashCode();
        return result;
    }

    /**
     * Generates a move that does the following.
     * <ol>
     * <li>Adds the train</li>
     * <li>Adds a cargo bundle to represent the cargo the train is carrying</li>
     * <li>Adds a schedule for the train</li>
     * <li>Adds transaction to pay for the train</li>
     * <li>Init. the trains position and motion</li>
     * <li>Checks that the player can afford the train</li>
     * </ol>
     */
    @Override
    public Move generate(UnmodifiableWorld world) {
        // Add train to train list.
        int id = world.allocateTrainId(player);
        Train train = new Train(id, new TrainConfiguration(engineId, wagons));
        train.getRuntimeState().setSchedule(schedule);
        // add train position.
        PathOnTiles path = TrainMovement.initPositionTrainGetPath(world, point, engineId, wagons);
        TrainMotion motion = TrainMovement.initPositionTrainGetMotion(path, engineId, wagons);
        train.getRuntimeState().addActivity(motion);
        AddTrainMove addTrain = new AddTrainMove(player, train);

        // Pay for the train.
        // Determine the price of the train.
        Money price = world.getEngine(engineId).getPrice();
        Transaction transaction = new ItemTransaction(TransactionCategory.TRAIN, Money.opposite(price), world.getClock().getCurrentTime(), 1, engineId);

        return CompositeMove.of(addTrain, AddTransactionMove.affordable(player, transaction));
    }

}
