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

package freerails.model.construction;

import freerails.model.map.TileTransition;
import freerails.model.player.Player;
import freerails.model.station.Station;
import freerails.model.track.TrackOverlapResult;
import freerails.model.track.TrackPiece;
import freerails.model.track.TrackType;
import freerails.model.world.TerrainTile;
import freerails.model.world.UnmodifiableWorld;
import freerails.util.IdentifiableUtils;
import freerails.util.geometry.IntPoint2D;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

/**
 * Rules for where track, stations, and industries may be built on the world map.
 */
public final class PlacementRules {

    /** Prevents instantiation of this utility class. */
    private PlacementRules() {
    }

    /**
     * This method may be called under 3 possible conditions: (1) when a station
     * is getting built, (2) when a station is getting upgraded, (3) when a
     * station is getting removed. Stations at the same coordinate are ignored,
     * as that represents an upgrade rather than a separate placement.
     *
     * @param world world whose stations are checked
     * @param location proposed station coordinate
     * @param trackPiece proposed station track piece
     * @return success if the proposed station does not overlap another station
     */
    public static TrackOverlapResult checkForOverlap(UnmodifiableWorld world, IntPoint2D location, TrackPiece trackPiece) {
        /*
         * Fix for 915945 (Stations should not overlap) Check that there is not
         * another station whose radius overlaps with the one we are building.
         */
        TrackType thisStationType = trackPiece.trackType();
        assert thisStationType.isStation();

        // for all player
        for (Player player: world.getPlayers()) {
            // for all stations of a player
            for (Station station: world.getStations(player)) {
                /*
                 * Fix for bug 948675 - Can't upgrade station types If locations
                 * are the same, then we are upgrading a station so it doesn't
                 * matter if the radii overlap.
                 */
                if (location.equals(station.getLocation())) {
                    continue;
                }

                TerrainTile tile = world.getTile(station.getLocation());
                TrackType otherStationType = tile.trackPiece().trackType();
                assert otherStationType.isStation();

                int sumOfRadii = otherStationType.getStationRadius() + thisStationType.getStationRadius();
                int sumOfRadiiSquared = sumOfRadii * sumOfRadii;
                IntPoint2D delta = IntPoint2D.subtract(station.getLocation(), location);

                // Do radii overlap?
                boolean xOverlap = sumOfRadiiSquared >= delta.x() * delta.x();
                boolean yOverlap = sumOfRadiiSquared >= delta.y() * delta.y();

                if (xOverlap && yOverlap) {
                    String message = "Too close to " + station.getStationName();

                    return TrackOverlapResult.failure(message);
                }
            }
        }

        return TrackOverlapResult.success();
    }

    /**
     * Tests whether a flat-track template conflicts diagonally with track on
     * the tiles directly above or below the supplied tile.
     *
     * @param point tile coordinate being checked
     * @param trackTemplate 8-bit directional mask to test
     * @param world world containing neighboring track
     * @return {@code true} if no diagonal conflict is detected
     */
    public static boolean noDiagonalTrackConflicts(IntPoint2D point, int trackTemplate, UnmodifiableWorld world) {
        IntPoint2D mapSize = world.getMapSize();

        int trackTemplateAbove = 0;
        if (point.y() > 0) {
            TerrainTile ft = world.getTile(new IntPoint2D(point.x(), point.y() - 1));
            TrackPiece tp = ft.trackPiece();
            if (tp != null) {
                trackTemplateAbove = tp.getTrackGraphicID();
            }
        }

        int trackTemplateBelow = 0;
        if (point.y() + 1 < mapSize.y()) {
            TerrainTile ft = world.getTile(new IntPoint2D(point.x(), point.y() + 1));
            TrackPiece tp = ft.trackPiece();
            if (tp != null) {
                trackTemplateBelow = tp.getTrackGraphicID();
            }
        }

        boolean conflictAbove = hasConnection(trackTemplate, TileTransition.NORTH_WEST)
                && hasConnection(trackTemplateAbove, TileTransition.SOUTH_WEST)
                || hasConnection(trackTemplate, TileTransition.NORTH_EAST)
                && hasConnection(trackTemplateAbove, TileTransition.SOUTH_EAST);
        boolean conflictBelow = hasConnection(trackTemplate, TileTransition.SOUTH_WEST)
                && hasConnection(trackTemplateBelow, TileTransition.NORTH_WEST)
                || hasConnection(trackTemplate, TileTransition.SOUTH_EAST)
                && hasConnection(trackTemplateBelow, TileTransition.NORTH_EAST);

        return !conflictAbove && !conflictBelow;
    }

    /**
     * Tests whether replacing a track piece with another creates a diagonal
     * conflict.
     *
     * @param point tile coordinate being changed
     * @param before track piece before the change, or {@code null}
     * @param after track piece after the change, or {@code null}
     * @param world world containing neighboring track
     * @return {@code true} if neither configuration conflicts diagonally
     */
    public static boolean noDiagonalTrackConflictsForChange(
            IntPoint2D point, TrackPiece before, TrackPiece after, UnmodifiableWorld world) {
        return (before == null || noDiagonalTrackConflicts(point, before.getTrackGraphicID(), world))
                && (after == null || noDiagonalTrackConflicts(point, after.getTrackGraphicID(), world));
    }

    /**
     * Tests whether the track on a tile should be upgraded to a track type: the tile has track of
     * another type that belongs to the player and is not a station.
     *
     * @param world world containing the track
     * @param player the player who upgrades
     * @param location the tile
     * @param trackTypeId the track type to upgrade to
     * @return {@code true} if the track should be upgraded
     */
    public static boolean shouldUpgradeTrack(UnmodifiableWorld world, Player player, IntPoint2D location, int trackTypeId) {
        TrackPiece trackPiece = world.getTile(location).trackPiece();
        return trackPiece != null
                && trackPiece.trackType().getId() != trackTypeId
                && !trackPiece.trackType().isStation()
                && trackPiece.playerId() == player.getId();
    }

    /**
     * Checks whether a station can be placed at a location: on the map, on existing connected
     * track, and not on another station.
     *
     * @param world world to check in
     * @param location where the station would be placed, or {@code null}
     * @return the reason why the station cannot be placed, or empty if it can
     */
    public static Optional<String> checkStationPlacement(@NotNull UnmodifiableWorld world, IntPoint2D location) {
        if (location == null || !world.boundsContain(location)) {
            return Optional.of("A station must be built on the map.");
        }
        TrackPiece trackPiece = world.getTile(location).trackPiece();
        if (trackPiece != null && trackPiece.trackType().isStation()) {
            return Optional.of("There is already a station here.");
        }
        if (trackPiece == null || trackPiece.trackConfiguration().get8bitTemplate() == 0) {
            return Optional.of("A station must be placed on existing connected track.");
        }
        return Optional.empty();
    }

    /**
     * Checks whether an industry of a terrain type can be built at a location: the location must
     * be on the map and the terrain type must exist and have an industry build cost.
     *
     * @param world world to check in
     * @param location where the industry would be built, or {@code null}
     * @param terrainId terrain type of the industry
     * @return the reason why the industry cannot be built, or empty if it can
     */
    public static Optional<String> checkIndustryBuild(UnmodifiableWorld world, IntPoint2D location, int terrainId) {
        if (location == null || !world.boundsContain(location)) {
            return Optional.of("Select a valid map tile before building an industry.");
        }
        if (!IdentifiableUtils.containsId(terrainId, world.getTerrains())
                || world.getTerrain(terrainId).getIndustryBuildCost() == null) {
            return Optional.of("This industry cannot be built.");
        }
        return Optional.empty();
    }
    /**
     * Tests whether a directional mask includes the supplied transition.
     *
     * @param template directional mask
     * @param transition transition to test
     * @return {@code true} if the transition is included
     */
    private static boolean hasConnection(int template, TileTransition transition) {
        return (template & transition.get8bitTemplate()) != 0;
    }
}
