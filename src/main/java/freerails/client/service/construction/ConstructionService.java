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

package freerails.client.service.construction;

import freerails.client.concurrent.GameExecutor;
import freerails.client.session.GameSession;
import freerails.model.construction.BuildTrackStrategy;
import freerails.model.map.TileTransition;
import freerails.model.track.TrackPiece;
import freerails.model.world.UnmodifiableWorld;
import freerails.move.MoveStatus;
import freerails.util.geometry.IntPoint2D;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/**
 * The construction services of one game: planning and building track, and building stations.
 * The public methods may be called from any thread; they run their work on the
 * {@link GameExecutor} and return futures. When the game has no track types, building reports
 * that it is unavailable.
 * <p>
 * The cursor messages and track changes of the services are reported on the game executor.
 */
public final class ConstructionService {

    /** The message of a failed build when the game has no track types. */
    static final String UNAVAILABLE = "This game has no track types.";

    private final GameExecutor executor;
    private final UnmodifiableWorld world;
    private final BuildSettings settings;
    private final TrackPlanner planner;
    private final TrackBuilder trackBuilder;
    private final StationPlacement stationPlacement;

    /**
     * Creates the services.
     *
     * @param executor runs the work on the game
     * @param world the world of the game
     * @param settings the build settings
     * @param planner the track planner
     * @param trackBuilder the track builder, or {@code null} if the game has no track types
     * @param stationPlacement the station placement, or {@code null} if the game has no track types
     */
    ConstructionService(GameExecutor executor, UnmodifiableWorld world, BuildSettings settings, TrackPlanner planner,
                        TrackBuilder trackBuilder, StationPlacement stationPlacement) {
        this.executor = Objects.requireNonNull(executor, "executor");
        this.world = Objects.requireNonNull(world, "world");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.planner = Objects.requireNonNull(planner, "planner");
        this.trackBuilder = trackBuilder;
        this.stationPlacement = stationPlacement;
    }

    /**
     * Creates the services for the session's current world, which a new game starts with the
     * default track types of. Call it on the game executor.
     *
     * @param session the session, whose world and player are known
     * @param executor runs the work on the game
     * @param cursorMessages receives the message to show at the cursor, or {@code null} for none
     * @param trackChanges hears of track the planner built or removed
     * @return the services
     */
    public static ConstructionService create(GameSession session, GameExecutor executor,
                                             Consumer<String> cursorMessages, Consumer<TrackChange> trackChanges) {
        UnmodifiableWorld world = Objects.requireNonNull(session.getWorld(), "world");
        BuildSettings settings = BuildSettings.forWorld(world);
        TrackPlanner planner = new TrackPlanner(world, session, settings, cursorMessages, trackChanges);
        if (world.getTrackTypes().isEmpty()) {
            return new ConstructionService(executor, world, settings, planner, null, null);
        }
        return new ConstructionService(executor, world, settings, planner, new TrackBuilder(session, settings),
                new StationPlacement(new StationBuilder(session), session, settings, cursorMessages));
    }

    /**
     * Returns the build settings, which may be read and changed from any thread.
     *
     * @return the build settings
     */
    public BuildSettings settings() {
        return settings;
    }

    /**
     * Returns whether the game has track types, so track and stations can be built.
     *
     * @return whether building is available
     */
    public boolean isAvailable() {
        return trackBuilder != null;
    }

    /**
     * Selects the track types to build with: one for track, and optionally one for bridges and
     * one for tunnels.
     *
     * @param trackTypeIds the track type ids, in the order track, bridge, tunnel; {@code null}
     *                     for a category without a type
     * @return completes when the track types are selected
     */
    public CompletableFuture<Void> selectTrackTypes(List<Integer> trackTypeIds) {
        return executor.run(() -> settings.setTrackStrategy(
                BuildTrackStrategy.getMultipleRuleInstance(trackTypeIds, world)));
    }

    /**
     * Plans track from one tile to another in the current build mode. The plan is searched for
     * gradually by {@link #step()}. Nothing is planned in the modes without a track preview.
     *
     * @param from the start tile
     * @param to the end tile
     * @return completes when the search is set up
     */
    public CompletableFuture<Void> planTo(IntPoint2D from, IntPoint2D to) {
        return executor.run(() -> {
            if (trackBuilder != null && settings.mode().hasTrackPreview() && !from.equals(to)) {
                planner.setProposedTrack(from, to, trackBuilder);
            }
        });
    }

    /**
     * Drops the current plan.
     *
     * @return completes when the plan is dropped
     */
    public CompletableFuture<Void> cancelPlan() {
        return executor.run(planner::hide);
    }

    /**
     * Builds the track of a successful plan and drops the plan.
     *
     * @param from the tile where the plan starts, which is the cursor
     * @return the tile the cursor moves to, or empty if there was no successful plan
     */
    public CompletableFuture<Optional<IntPoint2D>> buildAlongPlan(IntPoint2D from) {
        return executor.supply(() -> {
            if (trackBuilder != null && planner.isBuilding() && planner.isBuildTrackSuccessful()) {
                return Optional.of(planner.updateWorld(from, trackBuilder));
            }
            planner.hide();
            return Optional.empty();
        });
    }

    /**
     * Builds track from a tile to its neighbour when the build mode is building track, as when
     * the cursor moves with the number pad.
     *
     * @param from the tile the cursor leaves
     * @param direction the direction to the neighbour
     * @return the result, or empty if no track is built in the current build mode
     */
    public CompletableFuture<Optional<MoveStatus>> moveCursorBuilding(IntPoint2D from, TileTransition direction) {
        return executor.supply(() -> {
            if (trackBuilder == null || settings.mode() != BuildMode.BUILD_TRACK) {
                return Optional.empty();
            }
            return Optional.of(trackBuilder.buildTrack(from, direction));
        });
    }

    /**
     * Selects the build mode. In the station mode the station type is selected too; leaving the
     * station mode drops the selected station type.
     *
     * @param mode the build mode
     * @param stationTypeId the station type to build with in the station mode, or {@code null}
     * @return completes when the mode is selected
     */
    public CompletableFuture<Void> selectMode(BuildMode mode, Integer stationTypeId) {
        Objects.requireNonNull(mode, "mode");
        return executor.run(() -> {
            if (mode == BuildMode.BUILD_STATION && stationTypeId != null && stationPlacement != null) {
                stationPlacement.chooseStationType(stationTypeId);
            } else {
                settings.setStationType(OptionalInt.empty());
            }
            settings.setMode(mode);
        });
    }

    /**
     * Selects the station type that the next station is built with.
     *
     * @param stationTypeId the station's track type
     * @return completes when the type is selected; fails if the game has no such station type
     */
    public CompletableFuture<Void> chooseStationType(int stationTypeId) {
        return executor.run(() -> {
            if (stationPlacement != null) {
                stationPlacement.chooseStationType(stationTypeId);
            }
        });
    }

    /**
     * Returns whether a click on the map builds a station: the build mode is the station mode
     * and a station type is selected.
     *
     * @return whether a click builds a station
     */
    public boolean isPlacingStation() {
        return settings.mode() == BuildMode.BUILD_STATION && settings.stationType().isPresent();
    }

    /**
     * Builds a station of the selected type. A successful build clears the selected station
     * type; the result is also shown as the cursor message.
     *
     * @param location the tile of the station
     * @return the result
     */
    public CompletableFuture<MoveStatus> buildStation(IntPoint2D location) {
        return executor.supply(() -> {
            if (stationPlacement == null) {
                return MoveStatus.fail(UNAVAILABLE);
            }
            return stationPlacement.buildStationAt(location);
        });
    }

    /**
     * Continues the search for a planned route. Call it on the game executor, as the game loop
     * does on each tick.
     */
    public void step() {
        planner.update();
    }

    /**
     * Returns whether the search for a planned route goes on. Call it on the game executor.
     *
     * @return whether {@link #step()} has work left
     */
    public boolean isSearching() {
        return planner.isSearching();
    }

    /**
     * Returns the planned track. Call it on the game executor.
     *
     * @return the planned track pieces by tile; a {@code null} piece is track to remove
     */
    public Map<IntPoint2D, TrackPiece> proposedTrack() {
        return planner.proposedTrack();
    }

    /**
     * Returns the tile the plan leads to. Call it on the game executor.
     *
     * @return the target tile, or {@code null} without a plan
     */
    public IntPoint2D targetPoint() {
        return planner.targetPoint();
    }

    /**
     * Drops the plan, which was made on a world that was replaced. Call it on the game executor.
     */
    public void worldReplaced() {
        planner.hide();
    }
}
