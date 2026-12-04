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
import freerails.model.player.Player;
import freerails.model.train.motion.TrainMotion;
import freerails.model.world.UnmodifiableWorld;
import freerails.model.world.World;
import freerails.move.CompositeMove;
import freerails.move.Move;
import freerails.move.MoveStatus;
import org.jetbrains.annotations.NotNull;

import java.io.Serial;

/**
 * Appends the next motion to a train's timeline of motions; this is the move
 * that moves trains.
 *
 * <p>A {@link TrainMotion} (also called an activity) holds the path, train
 * length, speed profile, duration, and state of one segment of the train's
 * movement. A train's position at any time is derived from its motions, so
 * moving a train means appending its next motion. Effects of a station stop,
 * such as cargo transfer and consist changes, are separate moves that are
 * combined with this one in a {@link CompositeMove}.
 *
 * @param player  owner of the train
 * @param trainId identifier of the train
 * @param motion  motion to append
 */
public record AddTrainMotionMove(@NotNull Player player, int trainId, @NotNull TrainMotion motion) implements Move {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Checks whether this move can be applied to the supplied world, which
     * requires the train to exist for the player.
     *
     * @param world the world whose state is used or updated
     * @return a status indicating whether the move can be applied
     */
    @NotNull
    @Override
    public MoveStatus applicable(@NotNull UnmodifiableWorld world) {
        if (!IdentifiableUtils.containsId(trainId, world.getTrains(player))) {
            return MoveStatus.fail("Unknown train");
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
        world.addActivity(player, trainId, motion);
    }


}
