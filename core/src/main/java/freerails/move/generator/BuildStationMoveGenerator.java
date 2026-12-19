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

/*
 *
 */
package freerails.move.generator;

import freerails.model.cargo.CargoBatchBundle;
import freerails.model.track.TrackType;
import freerails.move.map.ChangeTrackPieceMove;
import freerails.util.geometry.IntPoint2D;
import freerails.model.world.UnmodifiableWorld;
import freerails.model.player.Player;
import freerails.model.station.Station;
import freerails.model.track.TrackPiece;
import freerails.model.construction.PlacementRules;
import freerails.model.operations.StationLookup;
import freerails.model.operations.StationNames;
import freerails.model.operations.StationCargoSupply;
import freerails.move.station.AddStationMove;
import freerails.move.station.UpdateStationCargoPolicyMove;
import freerails.move.MoveGenerator;
import freerails.move.CompositeMove;
import freerails.move.Move;
import freerails.move.RefusedMove;
import org.jetbrains.annotations.NotNull;

import java.io.Serial;
import java.util.Optional;

/**
 * Generates a move that adds or upgrades a station.
 *
 * <p>The generated composite move changes the track type of the tile to the station
 * type and adds the new station. On a tile with a station of the player, it instead upgrades
 * that station to the larger type: the station keeps its identifier, name, waiting cargo, and
 * engine shop, and its supply and demand are those of the larger area. A location off the map or
 * without connected track, another player's station, and a station type that is not larger are
 * refused with a {@link RefusedMove}; everything else, such as cost, overlap with other
 * stations, terrain, and track ownership, is checked by the generated move.
 *
 * <p>Cost: {@link TrackCharges} appends the charges. Building or upgrading the
 * station changes the tile's track type, so the player pays the difference in
 * purchasing price between the station type and the tile's track type for the track
 * length (nothing if the station type costs less), plus the fixed cost of the
 * station type. The player must afford the charges: building fails if the
 * player cannot pay them. From then on the tile's track counts as station track for
 * yearly maintenance and the balance sheet; removing the station refunds half the
 * station type's purchasing price for the removed length.
 */
public class BuildStationMoveGenerator implements MoveGenerator {

    @Serial
    private static final long serialVersionUID = 1L;
    private final IntPoint2D location;
    private final int ruleNumber;
    private final Player player;

    /**
     * Creates an add station move generator from the supplied values.
     *
     * @param location the location
     * @param trackRule the track rule
     * @param player the player
     */
    public BuildStationMoveGenerator(IntPoint2D location, int trackRule, Player player) {
        this.location = location;
        ruleNumber = trackRule;
        this.player = player;
    }

    /**
     * Returns this generator building the station for the supplied player.
     *
     * @param player the player the generated move acts for
     * @return the rebound generator
     */
    @Override
    public @NotNull BuildStationMoveGenerator withPlayer(@NotNull Player player) {
        return new BuildStationMoveGenerator(location, ruleNumber, player);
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
        if (!(obj instanceof BuildStationMoveGenerator other)) return false;

        if (ruleNumber != other.ruleNumber) return false;
        if (!location.equals(other.location)) return false;
        return player.equals(other.player);
    }

    /**
     * Returns a hash code for this object.
     *
     * @return the hash code for this object
     */
    @Override
    public int hashCode() {
        int result;
        result = location.hashCode();
        result = 29 * result + ruleNumber;
        result = 29 * result + player.hashCode();
        return result;
    }

    /**
     * @param world the game world used by this operation
     * @return the move that adds the station to the world or upgrades it, or a refused move if
     *         that is not possible at the location
     */
    @Override
    public Move generate(UnmodifiableWorld world) {
        if (location != null && world.boundsContain(location)) {
            TrackPiece present = world.getTile(location).trackPiece();
            if (present != null && present.trackType().isStation()) {
                return generateUpgrade(world, present);
            }
        }
        Optional<String> refusal = PlacementRules.checkStationPlacement(world, location);
        if (refusal.isPresent()) {
            return new RefusedMove(refusal.get());
        }
        TrackPiece oldTrackPiece = world.getTile(location).trackPiece();
        TrackType trackType = world.getTrackType(ruleNumber);

        TrackPiece newTrackPiece = oldTrackPiece.withTrackType(trackType);
        Move upgradeTrackMove = new ChangeTrackPieceMove(player, oldTrackPiece, newTrackPiece, location);

        int stationId = world.allocateStationId(player);
        String stationName = StationNames.newStationName(world, location, stationId);

        Station station = new Station(stationId, location, stationName, CargoBatchBundle.EMPTY);
        StationCargoSupply.calculateCargoSupplyRateAtStation(world, ruleNumber, station);

        Move addStationMove = AddStationMove.of(player, station);

        Move move = CompositeMove.of(upgradeTrackMove, addStationMove);
        return TrackCharges.addTo(move, world, player);
    }

    /**
     * Generates the upgrade of the station at the location.
     *
     * @param world the game world
     * @param present the station's track piece
     * @return the move that upgrades the station, or a refused move if it cannot be upgraded
     */
    private Move generateUpgrade(UnmodifiableWorld world, TrackPiece present) {
        TrackType trackType = world.getTrackType(ruleNumber);
        Optional<String> refusal = PlacementRules.checkStationUpgrade(world, player, location, trackType);
        if (refusal.isPresent()) {
            return new RefusedMove(refusal.get());
        }
        Move changeTrack = new ChangeTrackPieceMove(player, present, present.withTrackType(trackType), location);

        Station station = new Station(world.getStation(player,
                StationLookup.getStationIdAtLocation(world, player, location)));
        StationCargoSupply.calculateCargoSupplyRateAtStation(world, ruleNumber, station);

        Move move = CompositeMove.of(changeTrack, UpdateStationCargoPolicyMove.of(player, station));
        return TrackCharges.addTo(move, world, player);
    }

}