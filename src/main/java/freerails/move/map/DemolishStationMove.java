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

package freerails.move.map;

import freerails.model.operations.StationRemoval;
import freerails.model.station.Station;
import freerails.model.train.Train;
import freerails.model.train.schedule.ScheduleState;
import freerails.model.player.Player;
import freerails.model.world.UnmodifiableWorld;
import freerails.model.world.World;
import freerails.move.ContainerMove;
import freerails.move.Move;
import freerails.move.station.RemoveStationMove;
import freerails.move.MoveStatus;
import freerails.move.train.UpdateTrainMove;
import org.jetbrains.annotations.NotNull;

import freerails.util.geometry.IntRectangle;
import java.io.Serial;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.Objects;
import java.util.Optional;

/**
 * This move removes a station from the station list and from the map,
 * together with the schedule updates of the owner's trains that stop at it.
 *
 * <p>It is the only move that may remove station track. {@link #applicable(UnmodifiableWorld)}
 * checks that the components form one consistent station removal: the track change
 * removes station track, the removed station is the track owner's station at that
 * location, and every train of the owner that stops at the station gets exactly the
 * schedule without those stops, with no other change.
 */
public final class DemolishStationMove implements ContainerMove, MapUpdateMove {

    @Serial
    private static final long serialVersionUID = 1L;

    private final List<Move> moves;
    private final ChangeTrackPieceMove trackChange;
    private final RemoveStationMove stationRemoval;
    private final List<UpdateTrainMove> scheduleUpdates;
    private final IntRectangle rectangle;

    /**
     * Creates a remove station composite move from the supplied values.
     *
     * @param trackChange the change that removes the station track
     * @param stationRemoval the removal of the station at the track change location
     * @param scheduleUpdates the schedule updates of the trains that stop at the station
     */
    public DemolishStationMove(@NotNull ChangeTrackPieceMove trackChange,
                                      @NotNull RemoveStationMove stationRemoval,
                                      @NotNull List<UpdateTrainMove> scheduleUpdates) {
        moves = components(trackChange, stationRemoval, scheduleUpdates);
        this.trackChange = trackChange;
        this.stationRemoval = stationRemoval;
        this.scheduleUpdates = List.copyOf(scheduleUpdates);
        rectangle = trackChange.getUpdatedTiles();
    }

    /**
     * Lists the components in application order.
     *
     * @param trackChange the track change
     * @param stationRemoval the station removal
     * @param scheduleUpdates the schedule updates
     * @return the components
     */
    private static List<Move> components(ChangeTrackPieceMove trackChange, RemoveStationMove stationRemoval,
                                         List<UpdateTrainMove> scheduleUpdates) {
        List<Move> moves = new ArrayList<>();
        moves.add(Objects.requireNonNull(trackChange));
        moves.add(Objects.requireNonNull(stationRemoval));
        moves.addAll(scheduleUpdates);
        return List.copyOf(moves);
    }

    /**
     * Returns the track change, the station removal, and the schedule updates, in application order.
     *
     * @return the immutable list of component moves
     */
    @NotNull
    @Override
    public List<Move> moves() {
        return moves;
    }

    /**
     * @return the change that removes the station track
     */
    public ChangeTrackPieceMove trackChange() {
        return trackChange;
    }

    /**
     * @return the bounds of the map tiles updated by station removal
     */
    @Override
    public IntRectangle getUpdatedTiles() {
        return rectangle;
    }

    /**
     * Checks the components and that they form one consistent station removal.
     *
     * @param world the world whose state is used
     * @return a status indicating whether the move can be applied
     */
    @NotNull
    @Override
    public MoveStatus applicable(@NotNull UnmodifiableWorld world) {
        if (!trackChange.removesStationTrack()) {
            return MoveStatus.fail("A station removal must remove station track.");
        }
        // Only the owner may remove a station, whatever the rules for other players' track.
        int stationOwnerId = trackChange.trackPieceBefore().playerId();
        if (trackChange.player().getId() != stationOwnerId) {
            return MoveStatus.fail("Only the owner may remove a station.");
        }
        MoveStatus status = trackChange.checkTrackChange(world);
        if (!status.isSuccess()) {
            return status;
        }

        Player owner = stationRemoval.player();
        if (owner.getId() != stationOwnerId) {
            return MoveStatus.fail("The removed station must belong to the owner of the station track.");
        }
        status = stationRemoval.applicable(world);
        if (!status.isSuccess()) {
            return status;
        }
        int stationId = stationRemoval.stationId();
        Optional<Station> station = world.getStations(owner).stream()
                .filter(candidate -> candidate.getId() == stationId)
                .findFirst();
        if (station.isEmpty() || !station.get().getLocation().equals(trackChange.location())) {
            return MoveStatus.fail("The removed station must be at the removed station track.");
        }

        return checkScheduleUpdates(world, owner, stationId);
    }

    /**
     * Checks that the schedule updates remove the station from exactly the owner's
     * trains that stop at it, and change nothing else.
     *
     * @param world the world whose state is used
     * @param owner the station owner
     * @param stationId the removed station
     * @return a status indicating whether the schedule updates are consistent
     */
    private MoveStatus checkScheduleUpdates(UnmodifiableWorld world, Player owner, int stationId) {
        Map<Integer, UpdateTrainMove> updatesByTrainId = new HashMap<>();
        for (UpdateTrainMove update : scheduleUpdates) {
            if (!update.getPlayer().equals(owner) || !update.changesOnlySchedule()
                    || updatesByTrainId.put(update.getTrainId(), update) != null) {
                return MoveStatus.fail("A station removal may only update the schedules of the owner's trains.");
            }
            MoveStatus status = update.applicable(world);
            if (!status.isSuccess()) {
                return status;
            }
        }

        Map<Integer, ScheduleState> expectedSchedules = StationRemoval.updatedSchedules(world, owner, stationId);
        for (Train train : world.getTrains(owner)) {
            UpdateTrainMove update = updatesByTrainId.remove(train.getId());
            ScheduleState expected = expectedSchedules.get(train.getId());
            if (expected == null) {
                if (update != null) {
                    return MoveStatus.fail("A station removal may only update trains that stop at the station.");
                }
                continue;
            }
            if (update == null || !expected.equals(update.getSchedule())) {
                return MoveStatus.fail("A station removal must remove the station from every schedule that stops at it.");
            }
        }
        return MoveStatus.OK;
    }

    /**
     * Applies the station track removal, the station removal, and the schedule updates.
     *
     * @param world the world whose state is updated
     */
    @Override
    public void apply(@NotNull World world) {
        MoveStatus status = applicable(world);
        if (!status.isSuccess()) {
            throw new RuntimeException(status.getMessage());
        }
        trackChange.applyTrackChange(world);
        stationRemoval.apply(world);
        for (UpdateTrainMove update : scheduleUpdates) {
            update.apply(world);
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
        return obj instanceof DemolishStationMove other && moves.equals(other.moves);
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
     * Returns a string representation of this object.
     *
     * @return the string
     */
    @Override
    public String toString() {
        return moves.stream().map(Move::toString).collect(Collectors.joining(", "));
    }
}
