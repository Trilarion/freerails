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

package freerails.move.generator;

import freerails.model.map.TileTransition;
import freerails.model.map.TransitionMask;
import freerails.model.operations.StationLookup;
import freerails.model.operations.StationRemoval;
import freerails.model.player.Player;
import freerails.model.track.NoTrackException;
import freerails.model.track.TrackPiece;
import freerails.model.track.TrackType;
import freerails.model.train.schedule.ScheduleState;
import freerails.model.world.UnmodifiableWorld;
import freerails.move.CompositeMove;
import freerails.move.map.ChangeTrackPieceMove;
import freerails.move.map.DemolishStationMove;
import freerails.move.map.MapUpdateMove;
import freerails.move.map.RequireTrackConnectionMove;
import freerails.move.station.RemoveStationMove;
import freerails.move.train.UpdateTrainMove;
import freerails.util.geometry.IntPoint2D;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Creates the moves that build, remove, and upgrade track, and the move that demolishes a
 * station together with its track. The track piece calculations themselves are done by
 * {@link TrackPiece}; charges are not included (see {@link TrackCharges}).
 */
public final class TrackMoves {

    private TrackMoves() {
    }

    /**
     * Creates the move that builds one track section between two neighboring tiles.
     *
     * @param from the tile the section starts on
     * @param direction the direction from {@code from} to the neighboring tile
     * @param typeA the track type used if there is no track on {@code from}
     * @param typeB the track type used if there is no track on the neighboring tile
     * @param world the game world being queried
     * @param player the player building the track
     * @return the build track move: the track changes on both tiles and the check that the
     *         section connects to existing track
     */
    public static CompositeMove buildTrack(IntPoint2D from, TileTransition direction, TrackType typeA, TrackType typeB, UnmodifiableWorld world, Player player) {
        IntPoint2D to = direction.createRelocatedPoint(from);
        ChangeTrackPieceMove a = buildTrackOnTile(from, direction, typeA, world, player);
        ChangeTrackPieceMove b = buildTrackOnTile(to, direction.getOpposite(), typeB, world, player);

        return new CompositeMove(List.of(a, b, new RequireTrackConnectionMove(player, from, to)));
    }

    /**
     * Creates the move that removes one track section between two neighboring
     * tiles. Removing the player's station track also removes the station and the
     * schedule stops at it.
     *
     * @param from the tile the section starts on
     * @param direction the direction from {@code from} to the neighboring tile
     * @param world the game world being queried
     * @param player the player removing the track
     * @return the remove track move: the track changes on both tiles
     * @throws NoTrackException if there is no track to remove
     * @throws IllegalStateException if the removal would remove another player's station
     */
    public static CompositeMove removeTrack(IntPoint2D from, TileTransition direction, UnmodifiableWorld world, Player player) {
        MapUpdateMove a = removeTrackOnTile(from, direction, world, player);
        MapUpdateMove b = removeTrackOnTile(direction.createRelocatedPoint(from), direction.getOpposite(), world, player);

        return new CompositeMove(List.of(a, b));
    }

    /**
     * Creates the move that changes the track type on a tile, keeping its configuration.
     *
     * @param location the tile to upgrade
     * @param trackType the new track type
     * @param world the game world being queried
     * @param player the player upgrading the track
     * @return the upgrade move
     * @throws NoTrackException if there is no track to upgrade
     * @throws IllegalStateException if the tile has station track, which is never upgraded
     */
    public static ChangeTrackPieceMove upgradeTrack(IntPoint2D location, TrackType trackType, UnmodifiableWorld world, Player player) {
        TrackPiece before = world.boundsContain(location) ? world.getTile(location).trackPiece() : null;
        if (before == null) {
            throw new NoTrackException("No track to upgrade.");
        }
        // We don't want to 'upgrade' a station to track. See bug 874416.
        if (before.trackType().isStation()) {
            throw new IllegalStateException("No need to upgrade track at station.");
        }
        return new ChangeTrackPieceMove(player, before, before.withTrackType(trackType), location);
    }

    /**
     * Creates the move that demolishes a station together with its station track.
     *
     * <p>The move applies, in order, the supplied track change, the removal of the
     * player's station at that location, and a schedule update for each of the
     * player's trains that stops at the station. Station and train identifiers are
     * per player, so only the station owner's trains are affected. This is the
     * counterpart of {@link BuildStationMoveGenerator}. Unlike that generator it adds
     * no charges; the caller charges for the complete track removal.
     *
     * @param trackChange the change that replaces the station track piece with non-station track or no track
     * @param world the game world being queried
     * @param player the player owning the station
     * @return the move that removes the station track, the station, and the schedule stops at it
     * @throws IllegalArgumentException if the player has no station at the track change location
     */
    public static DemolishStationMove demolishStation(ChangeTrackPieceMove trackChange, UnmodifiableWorld world, Player player) {
        Integer stationId = StationLookup.getStationId(world, player, trackChange.location());
        if (stationId == null) {
            throw new IllegalArgumentException("Could not find a station at " + trackChange.location());
        }

        List<UpdateTrainMove> scheduleUpdates = new ArrayList<>();

        // Station IDs are per player, so only the owner's trains can stop at this station.
        for (Map.Entry<Integer, ScheduleState> entry : StationRemoval.updatedSchedules(world, player, stationId).entrySet()) {
            scheduleUpdates.add(new UpdateTrainMove(player, entry.getKey(), null, null, entry.getValue()));
        }

        return new DemolishStationMove(trackChange, new RemoveStationMove(player, stationId), scheduleUpdates);
    }

    /**
     * Returns the change that adds a connection on one tile.
     */
    private static ChangeTrackPieceMove buildTrackOnTile(IntPoint2D location, TransitionMask direction, TrackType trackType, UnmodifiableWorld world, Player player) {
        TrackPiece before = world.boundsContain(location) ? world.getTile(location).trackPiece() : null;
        // Existing track keeps its owner; only new track belongs to the builder.
        TrackPiece after = before != null
                ? before.withConnection(direction)
                : TrackPiece.create(direction, trackType, player.getId());

        return new ChangeTrackPieceMove(player, before, after, location);
    }

    /**
     * Returns the change that removes a connection on one tile; for station track
     * this is the complete station demolition.
     */
    private static MapUpdateMove removeTrackOnTile(IntPoint2D location, TransitionMask direction, UnmodifiableWorld world, Player player) {
        TrackPiece before = world.boundsContain(location) ? world.getTile(location).trackPiece() : null;
        if (before == null) {
            // Fix for bug [ 948670 ] Removing non-existent track
            throw new NoTrackException("No track to remove.");
        }
        TrackPiece after = before.withoutConnection(direction).orElse(null);

        ChangeTrackPieceMove trackChange = new ChangeTrackPieceMove(player, before, after, location);

        // Removing the station track also removes the station and the schedule stops at it.
        if (trackChange.removesStationTrack()) {
            if (before.playerId() != player.getId()) {
                throw new IllegalStateException("Not allowed to remove another player's station.");
            }
            return demolishStation(trackChange, world, player);
        }
        return trackChange;
    }
}
