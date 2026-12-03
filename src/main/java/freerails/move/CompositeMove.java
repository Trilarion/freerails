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

import java.io.Serial;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * A move composed of simple moves that are applied as one action.
 * <p>
 * All components are checked against the world before any of them is applied, and then
 * applied in order. So a component cannot rely on an earlier one to become applicable,
 * and the components must not interfere with each other: the move generator that combines
 * them is responsible for that. Conditions on the whole action, such as whether a player
 * can afford all its charges, are {@link CheckMove}s among the components.
 * <p>
 * A composite move has at least two components, none of them a composite move, and at
 * least one of them is not a check. Use {@link #of(List)} to combine moves that may be
 * fewer than two or composite moves themselves.
 */
public final class CompositeMove implements ContainerMove {

    @Serial
    private static final long serialVersionUID = 1L;
    private final List<Move> moves;

    /**
     * Creates a composite move that applies the supplied moves in order.
     *
     * @param moves the moves to execute in order
     * @throws IllegalArgumentException if there are fewer than two moves, a move is a composite
     *                                  move, or all moves are checks
     */
    public CompositeMove(@NotNull List<? extends Move> moves) {
        List<Move> components = List.copyOf(moves);
        if (components.size() < 2) {
            throw new IllegalArgumentException("A composite move needs at least two moves.");
        }
        for (Move move : components) {
            if (move instanceof CompositeMove) {
                throw new IllegalArgumentException("A composite move cannot contain a composite move.");
            }
        }
        if (components.stream().allMatch(CheckMove.class::isInstance)) {
            throw new IllegalArgumentException("A composite move needs a move that is not a check.");
        }
        this.moves = components;
    }

    /**
     * Combines moves into one move: the components of composite moves are taken in their place,
     * a single resulting move is returned as it is, and two or more become a composite move.
     *
     * @param moves the moves to combine, in application order
     * @return the combined move
     * @throws IllegalArgumentException if there is no move, or the moves are all checks
     */
    public static @NotNull Move of(@NotNull List<? extends Move> moves) {
        List<Move> flattened = new ArrayList<>();
        for (Move move : moves) {
            if (Objects.requireNonNull(move) instanceof CompositeMove composite) {
                flattened.addAll(composite.moves);
            } else {
                flattened.add(move);
            }
        }
        if (flattened.isEmpty()) {
            throw new IllegalArgumentException("There is no move to combine.");
        }
        if (flattened.size() == 1) {
            if (flattened.getFirst() instanceof CheckMove) {
                throw new IllegalArgumentException("A check alone is not a move.");
            }
            return flattened.getFirst();
        }
        return new CompositeMove(flattened);
    }

    /**
     * Combines moves into one move, as {@link #of(List)} does.
     *
     * @param moves the moves to combine, in application order
     * @return the combined move
     */
    public static @NotNull Move of(@NotNull Move... moves) {
        return of(Arrays.asList(moves));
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
     * Applies this move to the supplied world: after checking all components, applies the
     * components that are not checks in order. Checks change nothing, and they hold for the world
     * before the action, not for the world the earlier components have changed.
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
            if (!(move instanceof CheckMove)) {
                move.apply(world);
            }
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