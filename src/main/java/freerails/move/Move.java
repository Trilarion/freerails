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

package freerails.move;

import freerails.model.world.UnmodifiableWorld;
import freerails.model.world.World;
import org.jetbrains.annotations.NotNull;

import java.io.Serializable;

/**
 * All moves should implement this interface and obey the contract described below.
 * <p>
 * (1) They should be immutable.
 * <p>
 * (2) They should override {@code Object.equals()} to test for logical
 * equality.
 * <p>
 * (4) The changes they encapsulate should be stored in an address space
 * independent way, so that a move generated on a client can be serialised, sent
 * over a network, and then deserialized and executed on a server. To achieve
 * this, they should refer to items in the game world via either their
 * coordinates, e.g. tile 10,50, or their position in a list, e.g. train #4.
 * <p>
 * (6) The applicable method should test whether the move is
 * valid but leave the game world unchanged.
 * <p>
 * Moves may be combined with other moves that affect independent state unless
 * their documentation says otherwise. A {@link CompositeMove} checks all its
 * component moves against the same original world and then applies them in
 * order; the move generator that combines moves is responsible for combining
 * only moves that fit together. A {@link CheckMove} only checks the world.
 *
 * @see MoveStatus
 * @see World
 * @see CompositeMove
 * @see CheckMove
 */
public interface Move extends Serializable {

    /**
     * Tests whether this move can be applied on the specified world object.
     * The test must leave the world object unchanged.
     *
     * @param world world to test
     * @return the status indicating whether this move can be applied
     */
    @NotNull MoveStatus applicable(@NotNull UnmodifiableWorld world);

    /**
     * Applies the move on the specified world object.
     * <p>
     * The caller must have checked {@link #applicable(UnmodifiableWorld)} against the same
     * world; {@code apply} assumes that the move is applicable and does not check it again.
     * Applying a move that is not applicable is a programming error with undefined effects.
     *
     * @param world world to modify
     */
    void apply(@NotNull World world);

}