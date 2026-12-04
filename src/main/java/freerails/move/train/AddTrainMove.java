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


package freerails.move.train;

import freerails.model.cargo.ImmutableCargoBatchBundle;
import freerails.model.cargo.UnmodifiableCargoBatchBundle;
import freerails.model.player.Player;
import freerails.model.train.Train;
import freerails.model.train.TrainConfiguration;
import freerails.model.train.motion.TrainMotion;
import freerails.model.train.schedule.ScheduleState;
import freerails.model.train.schedule.UnmodifiableSchedule;
import freerails.model.world.UnmodifiableWorld;
import freerails.model.world.World;
import freerails.move.Move;
import freerails.move.MoveStatus;
import freerails.util.collections.BidirectionalIterator;
import freerails.util.IdentifiableUtils;
import org.jetbrains.annotations.NotNull;

import java.io.Serial;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Adds a new train to the world.
 * <p>
 * The move holds the data of the train, not a {@link Train}: it builds a new train each time it
 * is applied, so the move never shares a train with a world.
 *
 * @param player        the owner of the train
 * @param trainId       the identifier of the train
 * @param configuration the engine and wagons of the train
 * @param cargo         the cargo the train carries
 * @param schedule      the schedule of the train
 * @param motions       the motions of the train, oldest first
 */
public record AddTrainMove(@NotNull Player player, int trainId, @NotNull TrainConfiguration configuration,
                           @NotNull UnmodifiableCargoBatchBundle cargo, @NotNull UnmodifiableSchedule schedule,
                           @NotNull List<TrainMotion> motions) implements Move {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Creates a move that adds a train with the supplied data.
     *
     * @param player        the owner of the train
     * @param trainId       the identifier of the train
     * @param configuration the engine and wagons of the train
     * @param cargo         the cargo the train carries
     * @param schedule      the schedule of the train
     * @param motions       the motions of the train, oldest first
     */
    public AddTrainMove {
        Objects.requireNonNull(player);
        Objects.requireNonNull(configuration);
        cargo = new ImmutableCargoBatchBundle(Objects.requireNonNull(cargo));
        schedule = new ScheduleState(Objects.requireNonNull(schedule));
        motions = List.copyOf(motions);
    }

    /**
     * Returns the move that adds a train like the supplied one.
     *
     * @param player the owner of the train
     * @param train  the train whose data the move holds
     * @return the move
     */
    public static AddTrainMove of(@NotNull Player player, @NotNull Train train) {
        List<TrainMotion> motions = new ArrayList<>();
        BidirectionalIterator<TrainMotion> activities = train.getActivities();
        while (activities.hasNext()) {
            motions.add(activities.next());
        }
        return new AddTrainMove(player, train.getId(), train.getConfiguration(), train.getCargoBatchBundle(),
                train.getSchedule(), motions);
    }

    /**
     * Checks that the train does not exist yet, that its engine and wagons are known types and not
     * too many, and that it only stops at the owner's stations.
     *
     * @param world the world whose state is used or updated
     * @return a status indicating whether the move can be applied
     */
    @NotNull
    @Override
    public MoveStatus applicable(@NotNull UnmodifiableWorld world) {
        if (IdentifiableUtils.containsId(trainId, world.getTrains(player))) {
            return MoveStatus.fail("Train with id already existing.");
        }
        if (!IdentifiableUtils.containsId(configuration.engineId(), world.getEngines())) {
            return MoveStatus.fail("Unknown engine type ID " + configuration.engineId());
        }
        MoveStatus status = TrainChecks.checkWagons(world, configuration.wagonTypes());
        if (!status.isSuccess()) {
            return status;
        }
        return TrainChecks.checkSchedule(world, player, schedule);
    }

    /**
     * Applies this move to the supplied world.
     *
     * @param world the world whose state is used or updated
     */
    @Override
    public void apply(@NotNull World world) {
        Train train = new Train(trainId, configuration);
        train.setCargoBatchBundle(cargo);
        train.setSchedule(schedule);
        for (TrainMotion motion : motions) {
            train.addActivity(motion);
        }
        world.addTrain(player, train);
    }
}
