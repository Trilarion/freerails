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

import freerails.util.IdentifiableUtils;
import freerails.model.cargo.ImmutableCargoBatchBundle;
import freerails.model.cargo.UnmodifiableCargoBatchBundle;
import freerails.model.player.Player;
import freerails.model.train.Train;
import freerails.model.train.TrainConfiguration;
import freerails.model.train.TrainRuntimeState;
import freerails.model.train.schedule.ScheduleState;
import freerails.model.train.schedule.UnmodifiableSchedule;
import freerails.model.world.UnmodifiableWorld;
import freerails.model.world.World;
import freerails.move.Move;
import freerails.move.MoveStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.Serial;
import java.util.List;
import java.util.Objects;

/**
 * Updates the cargo, the wagons, or the schedule of a player's train. A part that is
 * {@code null} stays as it is.
 *
 * @param player           the owner of the train
 * @param trainId          the identifier of the train
 * @param cargoBatchBundle the cargo the train carries afterwards, or {@code null}
 * @param consist          the wagon types of the train afterwards, or {@code null}
 * @param schedule         the schedule of the train afterwards, or {@code null}
 */
public record UpdateTrainMove(@NotNull Player player, int trainId, @Nullable UnmodifiableCargoBatchBundle cargoBatchBundle,
                              @Nullable List<Integer> consist, @Nullable UnmodifiableSchedule schedule) implements Move {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Creates an update train move from the supplied values.
     *
     * @param player           the owner of the train
     * @param trainId          the identifier of the train
     * @param cargoBatchBundle the cargo the train carries afterwards, or {@code null}
     * @param consist          the wagon types of the train afterwards, or {@code null}
     * @param schedule         the schedule of the train afterwards, or {@code null}
     * @throws IllegalArgumentException if all parts are {@code null}
     */
    public UpdateTrainMove {
        Objects.requireNonNull(player);
        if (cargoBatchBundle == null && consist == null && schedule == null) {
            throw new IllegalArgumentException("Not all parameters can be null.");
        }
        cargoBatchBundle = cargoBatchBundle == null ? null : new ImmutableCargoBatchBundle(cargoBatchBundle);
        consist = consist == null ? null : List.copyOf(consist);
        schedule = schedule == null ? null : new ScheduleState(schedule);
    }

    /**
     * Returns whether the move only changes the schedule.
     *
     * @return {@code true} if only the schedule is changed
     */
    public boolean changesOnlySchedule() {
        return schedule != null && cargoBatchBundle == null && consist == null;
    }

    /**
     * Checks that the train exists, that its new wagons are known types and not too many, and
     * that its new schedule only stops at the owner's stations.
     *
     * @param world the world whose state is used or updated
     * @return a status indicating whether the move can be applied
     */
    @Override
    public @NotNull MoveStatus applicable(@NotNull UnmodifiableWorld world) {
        if (!IdentifiableUtils.containsId(trainId, world.getTrains(player))) {
            return MoveStatus.fail("Unknown train");
        }
        if (consist != null) {
            MoveStatus status = TrainChecks.checkWagons(world, consist);
            if (!status.isSuccess()) {
                return status;
            }
        }
        if (schedule != null) {
            return TrainChecks.checkSchedule(world, player, schedule);
        }
        return MoveStatus.OK;
    }

    /**
     * Applies this move to the supplied world.
     *
     * @param world the world whose state is used or updated
     */
    @Override
    public void apply(@NotNull World world) {
        Train train = world.getTrain(player, trainId);
        TrainRuntimeState runtimeState = train.getRuntimeState();
        if (cargoBatchBundle != null) {
            runtimeState.setCargoBatchBundle(cargoBatchBundle);
        }
        if (consist != null) {
            world.updateTrainConfiguration(player, trainId, new TrainConfiguration(train.getEngine(), consist));
        }
        if (schedule != null) {
            runtimeState.setSchedule(schedule);
        }
    }
}
