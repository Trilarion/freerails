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

import freerails.model.world.World;
import org.jetbrains.annotations.NotNull;

/**
 * A move that only checks the world: it may fail, but applying it changes nothing.
 * <p>
 * Check moves express conditions in a {@link CompositeMove}, such as whether a player can
 * afford all the charges of an action. Like every component, a check is evaluated against
 * the world before any component is applied; the composite move does not apply it again
 * afterwards, so its place among the components does not matter. A composite move must
 * contain at least one component that is not a check.
 * <p>
 * Implementations must not override {@link #apply(World)}.
 */
public interface CheckMove extends Move {

    /**
     * Checks that this move is applicable and changes nothing.
     *
     * @param world the world to check
     * @throws IllegalStateException if the check fails
     */
    @Override
    default void apply(@NotNull World world) {
        MoveStatus status = applicable(world);
        if (!status.isSuccess()) {
            throw new IllegalStateException(status.getMessage());
        }
    }
}
