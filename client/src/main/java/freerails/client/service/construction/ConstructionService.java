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
 * {@link GameExecutor} and return futures. When the game has no track types, nothing is built.
 * <p>
 * The cursor messages and track changes of the services are reported on the game executor.
 */
public final class ConstructionService {

    /** How long a station preview is kept before it is worked out again. */
    private static final long PREVIEW_AGE_MILLIS = 250;

    private final GameExecutor executor;
    private final UnmodifiableWorld world;
    private final BuildSettings settings;
    private final TrackPlanner planner;
    private final TrackBuilder trackBuilder;
    private final StationBuilder stationBuilder;
    private final Consumer<TrackChange> trackChanges;
    /** The station preview, kept for a short time because it tries a whole move. */
    private StationPreview stationPreview;
    private IntPoint2D stationPreviewTile;
    private OptionalInt stationPreviewType = OptionalInt.empty();
    private long stationPreviewTime;

    /**
     * Creates the services.
     *
     * @param executor runs the work on the game
     * @param world the world of the game
     * @param settings the build settings
     * @param planner the track planner
     * @param trackBuilder the track builder, or {@code null} if the game has no track types
     * @param stationBuilder the station builder, or {@code null} if the game has no track types
     * @param trackChanges hears of track built or removed
     */
    ConstructionService(GameExecutor executor, UnmodifiableWorld world, BuildSettings settings, TrackPlanner planner,
                        TrackBuilder trackBuilder, StationBuilder stationBuilder,
                        Consumer<TrackChange> trackChanges) {
        this.executor = Objects.requireNonNull(executor, "executor");
        this.world = Objects.requireNonNull(world, "world");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.planner = Objects.requireNonNull(planner, "planner");
        this.trackBuilder = trackBuilder;
        this.stationBuilder = stationBuilder;
        this.trackChanges = Objects.requireNonNull(trackChanges, "trackChanges");
    }

    /**
     * Creates the services for the session's current world, which a new game starts with the
     * default track types of. Call it on the game executor.
     *
     * @param session the session, whose world and player are known
     * @param executor runs the work on the game
     * @param cursorMessages receives the message to show at the cursor, or {@code null} to clear it
     * @param trackChanges hears of track built or removed
     * @return the services
     */
    public static ConstructionService create(GameSession session, GameExecutor executor,
                                             Consumer<String> cursorMessages, Consumer<TrackChange> trackChanges) {
        UnmodifiableWorld world = Objects.requireNonNull(session.getWorld(), "world");
        BuildSettings settings = BuildSettings.forWorld(world);
        TrackPlanner planner = new TrackPlanner(world, session, settings, cursorMessages, trackChanges);
        if (world.getTrackTypes().isEmpty()) {
            return new ConstructionService(executor, world, settings, planner, null, null, trackChanges);
        }
        return new ConstructionService(executor, world, settings, planner, new TrackBuilder(session, settings),
                new StationBuilder(session, settings, cursorMessages), trackChanges);
    }

    /**
     * Returns the build settings. Read and change them on the game executor.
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
     * Ends a drag on the map. In the station mode with a selected station type it builds a station
     * where the drag ends and shows the result as the cursor message; the type stays selected.
     * Otherwise it builds the track of a successful plan and drops the plan.
     *
     * @param from the tile where the plan starts, which is the cursor
     * @param to the tile where the drag ends
     * @return what was built
     */
    public CompletableFuture<DragEnd> finishDrag(IntPoint2D from, IntPoint2D to) {
        return executor.supply(() -> {
            if (stationBuilder != null && settings.mode() == BuildMode.BUILD_STATION
                    && stationBuilder.isStationTypeSelected()) {
                boolean built = stationBuilder.buildStation(to).isSuccess();
                stationPreview = null;
                return new DragEnd(Optional.empty(), built);
            }
            if (trackBuilder != null && planner.isPlanShown() && planner.isBuildTrackSuccessful()) {
                return new DragEnd(Optional.of(planner.buildPlanned(from, trackBuilder)), false);
            }
            planner.hide();
            return new DragEnd(Optional.empty(), false);
        });
    }

    /**
     * What the end of a drag built.
     *
     * @param cursor the tile the cursor moves to after building planned track, or empty if no
     *               track was built
     * @param stationBuilt whether a station was built
     */
    public record DragEnd(Optional<IntPoint2D> cursor, boolean stationBuilt) {}

    /**
     * Returns what the cursor shows at a tile in the station mode. It is worked out again when
     * the tile or the station type changes, and a few times a second, since track and money
     * change too. Call it on the game executor.
     *
     * @param cursor the tile of the cursor
     * @return the preview, or {@code null} outside the station mode or without a station type
     */
    public StationPreview stationPreview(IntPoint2D cursor) {
        if (stationBuilder == null || settings.mode() != BuildMode.BUILD_STATION) {
            stationPreview = null;
            return null;
        }
        long now = System.currentTimeMillis();
        if (stationPreview == null || !cursor.equals(stationPreviewTile)
                || !settings.stationType().equals(stationPreviewType) || now - stationPreviewTime > PREVIEW_AGE_MILLIS) {
            stationPreview = stationBuilder.preview(cursor);
            stationPreviewTile = cursor;
            stationPreviewType = settings.stationType();
            stationPreviewTime = now;
        }
        return stationPreview;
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
            MoveStatus status = trackBuilder.buildTrack(from, direction);
            if (status.isSuccess()) {
                trackChanges.accept(TrackChange.BUILT);
            }
            return Optional.of(status);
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
            if (mode == BuildMode.BUILD_STATION && stationTypeId != null && stationBuilder != null) {
                stationBuilder.chooseStationType(stationTypeId);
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
            if (stationBuilder != null) {
                stationBuilder.chooseStationType(stationTypeId);
            }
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
