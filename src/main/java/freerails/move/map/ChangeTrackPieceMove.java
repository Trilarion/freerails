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

import freerails.model.track.TrackType;
import freerails.model.world.*;
import freerails.move.MoveStatus;
import freerails.util.geometry.IntPoint2D;
import freerails.model.game.Rules;
import freerails.model.player.Player;
import freerails.model.track.TrackPiece;
import org.jetbrains.annotations.NotNull;

import freerails.util.geometry.IntRectangle;
import freerails.model.construction.PlacementRules;
import java.io.Serial;
import java.util.Objects;

/**
 * This Move adds, removes, or upgrades the track on a single tile. Track ownership
 * is checked against the acting player with {@link Rules#checkTrackChange}.

 * @param player the player making the change
 * @param trackPieceBefore the track piece present before the change, or {@code null}
 * @param trackPieceAfter the track piece to place, or {@code null} to remove track
 * @param location the map location of the terrain
 */
public record ChangeTrackPieceMove(Player player, TrackPiece trackPieceBefore, TrackPiece trackPieceAfter, IntPoint2D location) implements MapUpdateMove {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Creates a move that replaces the track piece at a map location.
     *
     * @param player the player making the change
     * @param trackPieceBefore the track piece present before the change, or {@code null}
     * @param trackPieceAfter the track piece to place, or {@code null} to remove track
     * @param location the map location of the tile or track section
     */
    public ChangeTrackPieceMove {
        Objects.requireNonNull(player);
    }

    /**
     * Returns the track piece that was present before this move.
     *
     * @return the previous track piece, or {@code null} if the tile had no track
     */
    public TrackPiece getOldTrackPiece() {
        return trackPieceBefore;
    }

    /**
     * Returns the track piece this move will place.
     *
     * @return the new track piece, or {@code null} if the move removes track
     */
    public TrackPiece getNewTrackPiece() {
        return trackPieceAfter;
    }

    /**
     * Checks whether this move can be applied to the supplied world. On its own,
     * this move must not remove station track: the station has to be removed in
     * the same action, which {@link DemolishStationMove} does.
     *
     * @param world the world whose state is used or updated
     * @return a status indicating whether the move can be applied
     */
    @NotNull
    @Override
    public MoveStatus applicable(@NotNull UnmodifiableWorld world) {
        if (removesStationTrack()) {
            return MoveStatus.fail("Station track can only be removed together with its station.");
        }
        return checkTrackChange(world);
    }

    /**
     * Returns whether this move replaces station track with non-station track or no track.
     *
     * @return true if this move removes station track
     */
    public boolean removesStationTrack() {
        return trackPieceBefore != null && trackPieceBefore.trackType().isStation()
                && (trackPieceAfter == null || !trackPieceAfter.trackType().isStation());
    }

    /**
     * Checks the track change itself with {@link PlacementRules#checkTrackChange}, without
     * the rule that station track is only removed together with its station.
     *
     * @param world the world whose state is used
     * @return a status indicating whether the track change can be applied
     */
    @NotNull
    MoveStatus checkTrackChange(@NotNull UnmodifiableWorld world) {
        return PlacementRules.checkTrackChange(world, player, location, trackPieceBefore, trackPieceAfter)
                .map(MoveStatus::fail)
                .orElse(MoveStatus.OK);
    }

    /**
     * Applies this move to the supplied world. {@code trackPieceBefore} is
     * checked against the current tile in {@link #applicable(UnmodifiableWorld)};
     * the replacement preserves the tile's terrain.
     *
     * @param world the world whose state is used or updated
     */
    @Override
    public void apply(@NotNull World world) {
        MoveStatus status = applicable(world);
        if (!status.isSuccess()) {
            throw new RuntimeException(status.getMessage());
        }
        setTrackPiece(world);
    }

    /**
     * Applies the track change after checking it with
     * {@link #checkTrackChange(UnmodifiableWorld)}, so that a station removal can
     * apply its station track removal.
     *
     * @param world the world whose state is updated
     */
    void applyTrackChange(@NotNull World world) {
        MoveStatus status = checkTrackChange(world);
        if (!status.isSuccess()) {
            throw new RuntimeException(status.getMessage());
        }
        setTrackPiece(world);
    }

    /**
     * Replaces the track piece at the location, preserving the tile's terrain.
     *
     * @param world the world whose state is updated
     */
    private void setTrackPiece(@NotNull World world) {
        TerrainTile oldTile = world.getTile(location);
        int terrain = oldTile.terrainTypeId();
        TerrainTile newTile = new TerrainTile(terrain, trackPieceAfter);
        world.setTile(location, newTile);
    }

    /**
     * @return the bounds of the map tiles updated by this move
     */
    @Override
    public IntRectangle getUpdatedTiles() {
        // If we are building or removing a station, we need to repaint/remove the station radius that appears on the map.
        int radius = 1;

        if (trackPieceAfter != null) {
            TrackType trackRuleAfter = trackPieceAfter.trackType();

            if (trackRuleAfter.isStation()) {
                radius = Math.max(radius, trackRuleAfter.getStationRadius());
            }
        }

        if (trackPieceBefore != null) {
            TrackType trackRuleBefore = trackPieceBefore.trackType();
            if (trackRuleBefore.isStation()) {
                radius = Math.max(radius, trackRuleBefore.getStationRadius());
            }
        }

        // Just to be safe.
        radius++;

        int x;
        int y;
        int width;
        int height;

        x = location.x() - radius;
        y = location.y() - radius;
        width = radius * 2 + 1;
        height = radius * 2 + 1;

        return new IntRectangle(x, y, width, height);
    }

}