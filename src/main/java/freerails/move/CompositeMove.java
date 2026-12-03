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

import freerails.util.collections.CollectionUtils;
import freerails.model.world.UnmodifiableWorld;
import freerails.model.world.World;
import org.jetbrains.annotations.NotNull;

import java.io.Serial;
import java.util.List;
import java.util.stream.Collectors;

/**
 * A move composed of a number of component moves that are applied as one action.
 * Component moves are validated against the original world and then applied in the
 * supplied order. An action whose components must also be validated together gets its
 * own {@link ContainerMove} implementation instead.
 */
public final class CompositeMove implements ContainerMove {

    @Serial
    private static final long serialVersionUID = 1L;
    private final List<Move> moves;

    /**
     * Creates a composite move that applies the supplied moves in order.
     *
     * @param moves the moves to execute in order
     */
    public CompositeMove(List<Move> moves) {
        this.moves = CollectionUtils.immutableList(moves);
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
        if (obj == null || getClass() != obj.getClass()) return false;

        return moves.equals(((CompositeMove) obj).moves);
    }

    /**
     * Returns the move at the specified position in this composite move.
     *
     * @param i the zero-based position of the move
     * @return the move at the specified position
     */
    public Move getMove(int i) {
        return moves.get(i);
    }

    /**
     * Returns a hash code for this object.
     *
     * @return the hash code for this object
     */
    @Override
    public int hashCode() {
        return moves.hashCode();
    }

    /**
     * Returns the component moves in their application order.
     *
     * @return the immutable list of component moves
     */
    @NotNull
    @Override
    public List<Move> getMoves() {
        return moves;
    }

    /**
     * Checks whether this move can be applied to the supplied world.
     *
     * @param world the world whose state is used or updated
     * @return a status indicating whether the move can be applied
     */
    @NotNull
    @Override
    public Status applicable(@NotNull UnmodifiableWorld world) {
        for (Move move : moves) {
            Status status = move.applicable(world);
            if (!status.isSuccess()) {
                return status;
            }
        }
        return Status.OK;
    }

    /**
     * Applies this move to the supplied world.
     *
     * @param world the world whose state is used or updated
     */
    @Override
    public void apply(@NotNull World world) {
        Status status = applicable(world);

        if (!status.isSuccess()) {
            throw new RuntimeException(status.getMessage());
        }

        for (Move move : moves) {
            move.apply(world);
        }
    }

    /**
     * Returns a string representation of this object.
     *
     * @return the string
     */
    @Override
    public String toString() {
        return moves.stream().map(Move::toString).collect(Collectors.joining(", "));
    }
}