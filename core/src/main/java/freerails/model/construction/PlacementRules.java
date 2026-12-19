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
import freerails.model.terrain.Terrain;
import freerails.model.terrain.TerrainCategory;
import freerails.model.track.TrackOverlapResult;
import freerails.model.track.TrackPiece;
import freerails.model.track.TrackType;
import freerails.model.track.TrackUtils;
import freerails.model.world.TerrainTile;
import freerails.model.world.UnmodifiableWorld;
import freerails.util.IdentifiableUtils;
import freerails.util.geometry.IntPoint2D;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.Optional;

/**
 * Rules for where track, stations, engine shops, and industries may be built on the world map.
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
     * Checks whether a new station can be placed at a location: on the map, on existing connected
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
     * Checks whether a player's station can be upgraded in place: the player must own the station
     * at the location, and the new station type must cover a larger area than the present one.
     *
     * @param world world to check in
     * @param player the player who upgrades
     * @param location the tile of the station, on the map
     * @param stationType the new station type
     * @return the reason why the station cannot be upgraded, or empty if it can
     */
    public static Optional<String> checkStationUpgrade(@NotNull UnmodifiableWorld world, @NotNull Player player,
                                                       @NotNull IntPoint2D location, @NotNull TrackType stationType) {
        TrackPiece trackPiece = world.getTile(location).trackPiece();
        if (trackPiece == null || !trackPiece.trackType().isStation()) {
            return Optional.of("There is no station to upgrade here.");
        }
        if (trackPiece.playerId() != player.getId()) {
            return Optional.of("The station here belongs to another player.");
        }
        if (!stationType.isStation() || stationType.getStationRadius() <= trackPiece.trackType().getStationRadius()) {
            return Optional.of("A station can only be upgraded to a larger one.");
        }
        return Optional.empty();
    }

    /**
     * Checks whether an industry of a terrain type can be built at a location: the location must
     * be on the map, the terrain type must exist and have an industry build cost, and the tile's
     * terrain must be allowed to change to it, see {@link #checkTerrainChange}.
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
        return checkTerrainChange(world, location, terrainId);
    }

    /**
     * Checks whether the terrain of a tile can change to another terrain type while keeping its
     * track: only clear terrain can change, and the tile's track must be allowed on the new
     * terrain.
     *
     * @param world world to check in
     * @param location the tile, on the map
     * @param terrainIdAfter the new terrain type
     * @return the reason why the terrain cannot change, or empty if it can
     */
    public static Optional<String> checkTerrainChange(@NotNull UnmodifiableWorld world, @NotNull IntPoint2D location,
                                                      int terrainIdAfter) {
        TerrainTile tile = world.getTile(location);
        if (world.getTerrain(tile.terrainTypeId()).getCategory() != TerrainCategory.COUNTRY) {
            return Optional.of("Can only build on clear terrain.");
        }
        TrackPiece trackPiece = tile.trackPiece();
        if (trackPiece != null) {
            TerrainCategory categoryAfter = world.getTerrain(terrainIdAfter).getCategory();
            if (!trackPiece.trackType().canBuildOnThisTerrainType(categoryAfter)) {
                return Optional.of("Can't keep " + trackPiece.trackType().getName() + " on "
                        + categoryAfter.toString().toLowerCase());
            }
        }
        return Optional.empty();
    }

    /**
     * Checks whether a player can replace the track piece at a location: the location must be on
     * the map, the change must be allowed by the track ownership {@link freerails.model.game.Rules},
     * the tile must hold {@code before}, the change must change something, both pieces must have
     * legal configurations, new track must suit the terrain, a new station must be placed on
     * existing connected track and must not overlap another station, and the change must not
     * create a diagonal conflict with neighboring track.
     * <p>
     * This does not check that station track is removed together with its station.
     *
     * @param world world to check in
     * @param player the player making the change
     * @param location the tile whose track changes
     * @param before the track piece expected on the tile, or {@code null} for none
     * @param after the track piece to place, or {@code null} to remove track
     * @return the reason why the change is not allowed, or empty if it is
     */
    public static Optional<String> checkTrackChange(@NotNull UnmodifiableWorld world, @NotNull Player player,
                                                    @NotNull IntPoint2D location, TrackPiece before,
                                                    TrackPiece after) {
        if (!world.boundsContain(location)) {
            return Optional.of("Tried to build track outside the map.");
        }

        Optional<String> ownershipRefusal = world.getRules().checkTrackChange(player.getId(), before, after);
        if (ownershipRefusal.isPresent()) {
            return ownershipRefusal;
        }

        if (!Objects.equals(world.getTile(location).trackPiece(), before)) {
            return Optional.of("Unexpected track piece found at location: " + location.x() + " ," + location.y());
        }
        if (Objects.equals(before, after)) {
            return Optional.of("Already the same track here!");
        }

        if (after != null && after.trackType().isStation() && !TrackUtils.canUpgradeToStation(before, after)) {
            return Optional.of("A station must be placed on existing connected track.");
        }

        if (before != null) {
            // Only the owner differs.
            if (after != null
                    && Objects.equals(before.trackConfiguration(), after.trackConfiguration())
                    && before.trackType().equals(after.trackType())) {
                return Optional.of("Already track here!");
            }
            if (!before.trackType().trackPieceIsLegal(before.trackConfiguration())) {
                return Optional.of("Illegal track configuration.");
            }
        }

        if (after != null) {
            Terrain terrain = world.getTerrain(world.getTile(location).terrainTypeId());
            if (!after.trackType().trackPieceIsLegal(after.trackConfiguration())) {
                return Optional.of("Illegal track configuration.");
            }
            if (!after.trackType().canBuildOnThisTerrainType(terrain.getCategory())) {
                return Optional.of("Can't build " + after.trackType().getName() + " on "
                        + terrain.getCategory().toString().toLowerCase());
            }
            if (after.trackType().isStation()) {
                TrackOverlapResult overlapResult = checkForOverlap(world, location, after);
                if (!overlapResult.isSuccess()) {
                    return Optional.of(overlapResult.message());
                }
            }
        }

        if (!noDiagonalTrackConflictsForChange(location, before, after, world)) {
            return Optional.of("Illegal track configuration - diagonal conflict");
        }
        return Optional.empty();
    }

    /**
     * Checks whether a player can build an engine shop at a location: the location must be one
     * of the player's stations, and that station must not have an engine shop yet.
     *
     * @param world world to check in
     * @param player the player who would own the engine shop
     * @param location where the engine shop would be built
     * @return the reason why the engine shop cannot be built, or empty if it can
     */
    public static Optional<String> checkEngineShopPlacement(@NotNull UnmodifiableWorld world, @NotNull Player player,
                                                            @NotNull IntPoint2D location) {
        boolean atStation = world.getStations(player).stream()
                .map(Station::getLocation)
                .anyMatch(location::equals);
        if (!atStation) {
            return Optional.of("Engine shops must be built at an existing station.");
        }
        if (world.getEngineShops(player).stream().anyMatch(shop -> shop.getLocation().equals(location))) {
            return Optional.of("An engine shop already exists at this station.");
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
