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

package freerails.move.mapupdatemove;

import freerails.model.finance.Statistics;
import freerails.model.player.Player;
import freerails.model.world.UnmodifiableWorld;
import freerails.model.world.World;
import freerails.move.ContainerMove;
import freerails.move.Move;
import freerails.move.Status;
import freerails.util.geometry.IntRectangle;
import org.jetbrains.annotations.NotNull;

import java.io.Serial;
import java.util.List;
import java.util.Objects;

/**
 * This Move adds, removes, or upgrades the track between two tiles. It consists of the track
 * changes on both tiles, which are checked against the original world and then applied in order.
 */
public final class ChangeTrackPieceCompositeMove implements ContainerMove, TrackMove {

    @Serial
    private static final long serialVersionUID = 1L;
    private final List<Move> moves;
    private final IntRectangle rectangle;
    private final Player player;

    /**
     * Creates a change track piece composite move from the supplied values.
     *
     * @param a the track change on the first tile
     * @param b the track change on the second tile
     * @param player the player
     */
    public ChangeTrackPieceCompositeMove(@NotNull TrackMove a, @NotNull TrackMove b, Player player) {
        moves = List.of(a, b);
        rectangle = a.getUpdatedTiles().union(b.getUpdatedTiles());
        this.player = player;
    }

    /**
     * Returns the track changes on both tiles, in application order.
     *
     * @return the immutable list of component moves
     */
    @NotNull
    @Override
    public List<Move> getMoves() {
        return moves;
    }

    /**
     * @return the bounds of the map tiles updated by this composite move
     */
    @Override
    public IntRectangle getUpdatedTiles() {
        return rectangle;
    }

    /**
     * Checks both track changes and that together they satisfy the connection rules.
     * Track ownership is checked by each {@link ChangeTrackPieceMove}.
     *
     * @param world the world whose state is used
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

        // must connect to existing track
        if (world.getRules().mustStayConnectedToExistingTrack()
                && Statistics.hasAnyTrackBeenBuilt(world, player)
                && moves.get(0) instanceof ChangeTrackPieceMove a
                && moves.get(1) instanceof ChangeTrackPieceMove b
                && a.trackPieceBefore() == null && b.trackPieceBefore() == null) {
            return Status.fail("Must connect to existing track");
        }
        return Status.OK;
    }

    /**
     * Applies both track changes to the supplied world.
     *
     * @param world the world whose state is updated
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
     * Returns whether this object is equal to the specified object.
     *
     * @param obj the object to compare with this object
     * @return true if this object is equal to the specified object, otherwise false
     */
    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof ChangeTrackPieceCompositeMove other)) {
            return false;
        }
        return moves.equals(other.moves) && Objects.equals(player, other.player);
    }

    /**
     * Returns a hash code for this object.
     *
     * @return the hash code for this object
     */
    @Override
    public int hashCode() {
        return Objects.hash(moves, player);
    }

    /**
     * Returns a string representation of this object.
     *
     * @return the string
     */
    @Override
    public String toString() {
        return moves.get(0) + ", " + moves.get(1);
    }
}
