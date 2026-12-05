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

import freerails.util.graph.PathFinderStatus;
import freerails.util.graph.PathNotFoundException;
import freerails.client.ClientConstants;
import freerails.client.session.GameSession;
import freerails.client.ModelRootProperty;
import freerails.model.track.TrackType;
import freerails.model.world.ProposedTrackWorld;
import freerails.model.track.NoTrackException;
import freerails.move.generator.TrackMoves;
import freerails.move.map.ChangeTrackPieceMove;
import freerails.move.map.DemolishStationMove;
import freerails.client.service.audio.SoundService;
import freerails.model.routing.*;
import freerails.model.construction.BuildTrackStrategy;
import freerails.model.construction.PlacementRules;
import freerails.move.CheckMove;
import freerails.move.CompositeMove;
import freerails.move.Move;
import freerails.move.MoveStatus;
import freerails.util.geometry.IntPoint2D;
import freerails.model.world.UnmodifiableWorld;
import freerails.model.player.Player;
import freerails.model.world.TerrainTile;
import freerails.model.map.TileTransition;
import freerails.model.track.TrackPiece;
import freerails.model.construction.TrackPathFinder;
import org.tinylog.Logger;
import org.tinylog.TaggedLogger;

import java.util.Objects;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Provides methods to change the proposed track and save it to the real world.
 *
 * <p>The preview is checked against a {@link ProposedTrackWorld}: the live world
 * with the track pieces proposed so far on top. Each preview step is generated and
 * checked against that view, so later steps build on earlier ones, and only the
 * changed track pieces are recorded; the world is never copied or changed.
 */
public class TrackPlanner {

    private static final TaggedLogger logger = Logger.tag("TrackPlanner");
    private final GameSession gameSession;
    private final TrackPathFinder trackPathFinder;
    private final PathOnTrackFinder pathOnTrackFinder;
    private final Player player;
    private final UnmodifiableWorld unmodifiableWorld;
    /** The live world with the proposed track on top; its proposed pieces are drawn. */
    private final ProposedTrackWorld preview;
    private boolean buildNewTrack = true;
    private List<IntPoint2D> builtTrack = new ArrayList<>();
    private boolean isBuildTrackSuccessful = false;
    private TileTransition[] path;
    private IntPoint2D startPoint;
    private IntPoint2D targetPoint;
    private boolean visible = false;

    /**
     * BuildTrackRenderer
     *
     * @param unmodifiableWorld ReadOnlyWorld
     */
    public TrackPlanner(UnmodifiableWorld unmodifiableWorld, GameSession gameSession) {
        preview = new ProposedTrackWorld(unmodifiableWorld);
        this.unmodifiableWorld = unmodifiableWorld;
        trackPathFinder = new TrackPathFinder(unmodifiableWorld, gameSession.getPlayer());
        pathOnTrackFinder = new PathOnTrackFinder(unmodifiableWorld);
        this.gameSession = gameSession;
        player = gameSession.getPlayer();
        this.gameSession.getProperties().setProperty(ModelRootProperty.PROPOSED_TRACK, preview.getProposedTrack());
    }

    /**
     * Utility method that gets the BuildTrackStrategy from the game session.
     */
    private BuildTrackStrategy getBuildTrackStrategy() {
        BuildTrackStrategy buildTrackStrategy = (BuildTrackStrategy) gameSession.getProperties().getProperty(ModelRootProperty.BUILD_TRACK_STRATEGY);
        return Objects.requireNonNull(buildTrackStrategy);
    }

    /**
     * Utility method that gets the cursor position from the game session.
     */
    private IntPoint2D getCursorPosition() {
        IntPoint2D point = (IntPoint2D) gameSession.getProperties().getProperty(ModelRootProperty.CURSOR_POSITION);

        // Check for null & make a defensive copy
        point = null == point ? new IntPoint2D() : point;

        if (!gameSession.getWorld().boundsContain(point)) {
            throw new IllegalStateException(String.valueOf(point));
        }

        return point;
    }

    /**
     * Hides and cancels any proposed track.
     */
    public void hide() {
        setVisible(false);
        setTargetPoint(null);
        reset();
    }

    /**
     * returns {@code true} if the track is being build - it is iff the
     * build track is shown
     *
     * @return boolean
     */
    public boolean isBuilding() {
        return visible;
    }

    /**
     * Returns true if all the track pieces can be successfully built.
     */
    public boolean isBuildTrackSuccessful() {
        return isBuildTrackSuccessful;
    }

    /**
     * Moves the cursor and plans the track along the path in the preview.
     */
    private void moveCursorMoreTiles(List<IntPoint2D> track) {
        moveCursorMoreTiles(track, null);
    }

    /**
     * Builds the track along the path with {@code trackBuilder} if it is not null;
     * otherwise plans it in the preview (see {@link #planBuildingTrack}).
     *
     * @param track        List
     * @param trackBuilder TrackBuilder
     */
    private MoveStatus moveCursorMoreTiles(List<IntPoint2D> track, TrackBuilder trackBuilder) {
        IntPoint2D oldPosition = getCursorPosition();

        if (!TileTransition.checkValidity(oldPosition, track.getFirst())) {
            throw new IllegalStateException(oldPosition + " and " + track.getFirst().toString());
        }

        MoveStatus status = null;
        int piecesOfNewTrack = 0;

        if (null != trackBuilder) {
            trackBuilder.setBuildTrackStrategy(getBuildTrackStrategy());
        }

        for (IntPoint2D point : track) {
            logger.debug("point" + point);
            logger.debug("oldPosition" + oldPosition);

            if (oldPosition.equals(point)) {
                logger.debug("(oldPosition.equals(point))" + point);

                continue;
            }

            TileTransition vector = TileTransition.getInstance(IntPoint2D.subtract(point, oldPosition));

            // If there is already track between the two tiles, do nothing
            TerrainTile tile = unmodifiableWorld.getTile(oldPosition);
            TrackPiece trackPiece = tile.trackPiece();
            if (trackPiece != null && trackPiece.trackConfiguration().contains(vector)) {
                oldPosition = point;
                continue;
            }
            piecesOfNewTrack++;

            if (trackBuilder != null) {
                status = trackBuilder.buildTrack(oldPosition, vector);
            } else {
                status = planBuildingTrack(oldPosition, vector);
            }

            if (status.isSuccess()) {
                setCursorMessage("");
            } else {
                setCursorMessage(status.getMessage());
                reset();

                return status;
            }

            oldPosition = point;
        }

        // Check whether there is already track at every point.
        if (piecesOfNewTrack == 0) {
            MoveStatus moveFailed = MoveStatus.fail("Track already here");
            setCursorMessage(moveFailed.getMessage());

            return moveFailed;
        }

        isBuildTrackSuccessful = true;

        // If track has actually been built, play the build track sound.
        if (trackBuilder != null && status.isSuccess()) {
            if (trackBuilder.getTrackBuilderMode() == BuildMode.BUILD_TRACK) {
                SoundService.getInstance().playSound(ClientConstants.SOUND_BUILD_TRACK, 0);
            }
        }

        return status;
    }

    /**
     * Plans building one track section from the specified point in the specified
     * direction: the section is checked against the preview and, if allowed,
     * proposed there.
     */
    private MoveStatus planBuildingTrack(IntPoint2D point, TileTransition tileTransition) {
        BuildTrackStrategy buildTrackStrategy = getBuildTrackStrategy();
        Optional<String> unbuildable = buildTrackStrategy.checkSection(preview, point, tileTransition);
        if (unbuildable.isPresent()) {
            return MoveStatus.fail(unbuildable.get());
        }
        BuildTrackStrategy.SectionTrackTypes trackTypes =
                buildTrackStrategy.getSectionRules(preview, point, tileTransition);
        TrackType trackTypeA = unmodifiableWorld.getTrackType(trackTypes.fromTrackTypeId());
        TrackType trackTypeB = unmodifiableWorld.getTrackType(trackTypes.toTrackTypeId());

        CompositeMove move = TrackMoves.buildTrack(point, tileTransition, trackTypeA, trackTypeB, preview, player);

        MoveStatus status = move.applicable(preview);
        if (status.isSuccess()) {
            propose(move);
        }
        return status;
    }

    /**
     * Proposes the track pieces a track move leaves on its tiles: both tiles of a
     * track section, or the single tile of an upgrade.
     *
     * @param move a track move
     */
    private void propose(Move move) {
        if (move instanceof CompositeMove(List<Move> moves)) {
            for (Move component : moves) {
                if (!(component instanceof CheckMove)) {
                    propose(component);
                }
            }
            return;
        }
        ChangeTrackPieceMove change = trackChangeOf(move);
        preview.propose(change.location(), change.trackPieceAfter());
    }

    /**
     * Cancels any proposed track and resets the pathfinder.
     */
    private void reset() {
        preview.clear();
        trackPathFinder.abandonSearch();
        builtTrack.clear();
        isBuildTrackSuccessful = false;
    }

    /**
     * Returns the current status of the track path search.
     * @return the path finder status for the active search
     */
    private PathFinderStatus searchStatus() {
        if (buildNewTrack) {
            return trackPathFinder.getStatus();
        }
        return pathOnTrackFinder.getStatus();
    }

    /**
     * Utility method that sets the CURSOR_MESSAGE property on the game session.
     */
    private void setCursorMessage(String s) {
        gameSession.getProperties().setProperty(ModelRootProperty.CURSOR_MESSAGE, s);
    }

    /**
     * Sets the proposed track: from the current cursor position to the
     * specified point.
     */
    public void setProposedTrack(IntPoint2D to, TrackBuilder trackBuilder) {

        IntPoint2D from = getCursorPosition();

        assert trackBuilder.getTrackBuilderMode() != BuildMode.INSPECT;
        assert trackBuilder.getTrackBuilderMode() != BuildMode.BUILD_STATION;
        buildNewTrack = trackBuilder.getTrackBuilderMode() == BuildMode.BUILD_TRACK;

        /*
         * If we have just found the route between the two points, don't waste
         * time doing it again.
         */
        if (null != targetPoint && null != startPoint && targetPoint.equals(to) && startPoint.equals(from) && searchStatus() != PathFinderStatus.SEARCH_NOT_STARTED) {
            return;
        }

        preview.clear();
        builtTrack.clear();
        isBuildTrackSuccessful = false;

        if (from.equals(to)) {
            hide();

            return;
        }

        // Check both points are on the map.
        if (!unmodifiableWorld.boundsContain(from) || !unmodifiableWorld.boundsContain(to)) {
            hide();

            return;
        }

        setTargetPoint(to);
        startPoint = from;

        try {

            BuildTrackStrategy bts = getBuildTrackStrategy();
            if (buildNewTrack) {
                trackPathFinder.setupSearch(from, to, bts);
            } else {
                pathOnTrackFinder.setupSearch(from, to);
            }
        } catch (PathNotFoundException e) {
            setCursorMessage(e.getMessage());

            return;
        }

        updateSearch();
    }

    /**
     * Sets the target point.
     *
     * @param newTargetPoint The m_targetPoint to set.
     */
    private void setTargetPoint(IntPoint2D newTargetPoint) {
        targetPoint = newTargetPoint;
        gameSession.getProperties().setProperty(ModelRootProperty.THINKING_POINT, newTargetPoint);
    }

    /**
     * Sets the visible.
     * @param show the show
     */
    private void setVisible(boolean show) {
        if (show == visible) {
            return;
        }
        if (show) {
            gameSession.getProperties().setProperty(ModelRootProperty.PROPOSED_TRACK, preview.getProposedTrack());
        } else {
            gameSession.getProperties().setProperty(ModelRootProperty.PROPOSED_TRACK, null);
        }
        visible = show;
    }

    /**
     * Performs the show operation.
     */
    public void show() {
        setVisible(true);
    }

    /**
     * Performs the update operation.
     */
    public void update() {
        // update search for path if necessary.
        if (searchStatus() == PathFinderStatus.SEARCH_PAUSED) {
            updateSearch();
        }
    }

    /**
     * Returns whether the path search is still in progress, so that further
     * {@link #update()} calls continue it. It is over once a path was found, no
     * path exists, or the search was abandoned because a preview step was refused
     * (see {@link #isBuildTrackSuccessful()}).
     *
     * @return true while the search is paused and not yet finished
     */
    public boolean isSearching() {
        return searchStatus() == PathFinderStatus.SEARCH_PAUSED;
    }

    /**
     * Updates the search, if the search is completed, the proposed track is
     * shown.
     */
    private void updateSearch() {
        PathFinderStatus result = buildNewTrack ? trackPathFinder.search(100) : pathOnTrackFinder.search(100);
        if (result == PathFinderStatus.PATH_NOT_FOUND) {
            setCursorMessage("Path not found.");
            return;
        }

        if (result == PathFinderStatus.PATH_FOUND) {
            if (buildNewTrack) {
                builtTrack = trackPathFinder.pathAsPoints();
                moveCursorMoreTiles(builtTrack);
            } else {
                boolean okSoFar = true;
                path = pathOnTrackFinder.pathAsVectors();
                BuildMode mode = getBuildMode();

                IntPoint2D location = new IntPoint2D(startPoint);
                Player fp = gameSession.getPlayer();
                for (TileTransition v : path) {
                    Move move;
                    attemptMove:
                    {

                        switch (mode) {
                            case REMOVE_TRACK:

                                try {
                                    move = TrackMoves.removeTrack(location, v, preview, fp);
                                } catch (NoTrackException | IllegalStateException e1) {
                                    logger.error(e1, "Could not generate track removal move.");
                                    break attemptMove;
                                }
                                break;

                            case UPGRADE_TRACK:

                                int trackRuleID = getBuildTrackStrategy().getRule(
                                        preview.getTile(location).terrainTypeId());

                                // Skip tiles without a selected track type, tiles that already have
                                // it, stations, and other players' track, which are never upgraded.
                                if (trackRuleID == -1
                                        || !PlacementRules.shouldUpgradeTrack(preview, fp, location, trackRuleID)) {
                                    break attemptMove;
                                }

                                ChangeTrackPieceMove m;
                                try {
                                    m = TrackMoves.upgradeTrack(
                                            location, unmodifiableWorld.getTrackType(trackRuleID), preview, fp);
                                } catch (NoTrackException | IllegalStateException e1) {
                                    logger.error(e1, "Could not generate track upgrade move.");
                                    break attemptMove;
                                }
                                move = m;
                                break;

                            default:
                                throw new IllegalStateException(mode.toString());
                        }

                        // Only show and plan changes that the track rules allow.
                        MoveStatus status = move.applicable(preview);
                        if (status.isSuccess()) {
                            propose(move);
                        } else {
                            okSoFar = false;
                            setCursorMessage(status.getMessage());
                        }
                    }// end of attemptMove
                    location = IntPoint2D.add(location, v.getD());
                }
                startPoint = new IntPoint2D(location);
                isBuildTrackSuccessful = okSoFar;
                if (okSoFar) {
                    setCursorMessage("");
                }
            }
            show();
        }
    }

    /**
     * Returns the single-tile track change of a track move component, including
     * the station track removal inside a station removal.
     *
     * @param move a component of a track move
     * @return the track change
     */
    private static ChangeTrackPieceMove trackChangeOf(Move move) {
        if (move instanceof DemolishStationMove stationRemoval) {
            return stationRemoval.trackChange();
        }
        return (ChangeTrackPieceMove) move;
    }

    /**
     * Returns the build mode.
     * @return the build mode
     */
    private BuildMode getBuildMode() {
        BuildMode mode;
        mode = (BuildMode) gameSession.getProperties().getProperty(ModelRootProperty.TRACK_BUILDER_MODE);
        return mode;
    }

    /**
     * Saves track into real world
     */
    public IntPoint2D updateWorld(TrackBuilder trackBuilder) {
        IntPoint2D actPoint = getCursorPosition();

        if (buildNewTrack) {
            if (!builtTrack.isEmpty()) {
                MoveStatus status = moveCursorMoreTiles(builtTrack, trackBuilder);

                // Note, reset() will have been called if moveStatus.success == false
                if (status.isSuccess()) {
                    actPoint = builtTrack.getLast();
                    builtTrack = new ArrayList<>();
                }
            }
        } else {
            trackBuilder.setBuildTrackStrategy(getBuildTrackStrategy());
            MoveStatus status = trackBuilder.buildTrack(actPoint, path);

            if (status.isSuccess()) {
                actPoint = targetPoint;
                setCursorMessage("");
                if (BuildMode.REMOVE_TRACK == getBuildMode()) {
                    SoundService.getInstance().playSound(ClientConstants.SOUND_REMOVE_TRACK, 0);
                } else {
                    SoundService.getInstance().playSound(ClientConstants.SOUND_BUILD_TRACK, 0);
                }
            } else {
                setCursorMessage(status.getMessage());
                reset();
            }
        }
        hide();

        return actPoint;
    }

}