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

import freerails.client.i18n.Messages;
import freerails.util.graph.PathFinderStatus;
import freerails.util.graph.PathNotFoundException;
import freerails.client.format.MoneyFormatter;
import freerails.client.session.GameSession;
import freerails.model.economy.Money;
import freerails.model.track.TrackType;
import freerails.model.world.ProposedTrackWorld;
import freerails.model.track.NoTrackException;
import freerails.move.generator.TrackCharges;
import freerails.move.generator.TrackMoves;
import freerails.move.map.ChangeTrackPieceMove;
import freerails.move.map.DemolishStationMove;
import freerails.model.routing.*;
import freerails.model.construction.BuildTrackStrategy;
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
import freerails.move.generator.TrackUpgrades;
import org.tinylog.Logger;
import org.tinylog.TaggedLogger;

import java.util.Objects;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Provides methods to change the proposed track and save it to the real world.
 *
 * <p>The preview is checked against a {@link ProposedTrackWorld}: the live world
 * with the track pieces proposed so far on top. Each preview step is generated and
 * checked against that view, so later steps build on earlier ones, and only the
 * changed track pieces are recorded; the world is never copied or changed. The prices of the
 * steps are added up, and the total is shown at the cursor with the finished preview.
 */
public class TrackPlanner {

    private static final TaggedLogger logger = Logger.tag("TrackPlanner");
    private final GameSession gameSession;
    private final BuildSettings settings;
    private final Consumer<String> cursorMessages;
    private final Consumer<TrackChange> trackChanges;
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
    /** What building the plan costs the player. */
    private TrackCharges.Price plannedPrice = TrackCharges.Price.ZERO;
    /** Whether the message at the cursor is the price of the plan. */
    private boolean priceShown = false;

    /**
     * Creates a track planner for a world.
     *
     * @param unmodifiableWorld the world the track is planned in
     * @param gameSession the loaded game
     * @param settings the build mode and track types, shared with the other construction services
     * @param cursorMessages receives the message to show at the cursor, or {@code null} for none
     * @param trackChanges hears of track the planner built or removed
     */
    public TrackPlanner(UnmodifiableWorld unmodifiableWorld, GameSession gameSession, BuildSettings settings,
                        Consumer<String> cursorMessages, Consumer<TrackChange> trackChanges) {
        preview = new ProposedTrackWorld(unmodifiableWorld);
        this.unmodifiableWorld = unmodifiableWorld;
        trackPathFinder = new TrackPathFinder(unmodifiableWorld, gameSession.getPlayer());
        pathOnTrackFinder = new PathOnTrackFinder(unmodifiableWorld);
        this.gameSession = gameSession;
        this.settings = Objects.requireNonNull(settings, "settings");
        this.cursorMessages = Objects.requireNonNull(cursorMessages, "cursorMessages");
        this.trackChanges = Objects.requireNonNull(trackChanges, "trackChanges");
        player = gameSession.getPlayer();
    }

    /**
     * Returns the track types to build.
     */
    private BuildTrackStrategy getBuildTrackStrategy() {
        return Objects.requireNonNull(settings.trackStrategy());
    }

    /**
     * Checks that a tile is on the map.
     *
     * @param point the tile
     * @return the tile
     * @throws IllegalStateException if the tile is outside the map
     */
    private IntPoint2D requireOnMap(IntPoint2D point) {
        if (!gameSession.getWorld().boundsContain(point)) {
            throw new IllegalStateException(String.valueOf(point));
        }
        return point;
    }

    /**
     * Returns the planned track while it is shown.
     *
     * @return the planned track pieces by tile, a null piece for removed track; empty when no
     *         track is shown
     */
    public Map<IntPoint2D, TrackPiece> proposedTrack() {
        return visible ? preview.getProposedTrack() : Map.of();
    }

    /**
     * Returns the tile the track is planned to.
     *
     * @return the target tile, or {@code null} if no track is planned
     */
    public IntPoint2D targetPoint() {
        return targetPoint;
    }

    /**
     * Hides and cancels any proposed track, and its price.
     */
    public void hide() {
        clearPrice();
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
    public boolean isPlanShown() {
        return visible;
    }

    /**
     * Returns whether all the track pieces can be built.
     *
     * @return whether the planned track can be built
     */
    public boolean isBuildTrackSuccessful() {
        return isBuildTrackSuccessful;
    }

    /**
     * Plans the track along the path in the preview.
     *
     * @param from the tile the path starts from
     * @param track the tiles of the path
     * @return success, or the reason the track cannot be built
     */
    private MoveStatus layAlongPath(IntPoint2D from, List<IntPoint2D> track) {
        return layAlongPath(from, track, null);
    }

    /**
     * Builds the track along the path with {@code trackBuilder} if it is not null;
     * otherwise plans it in the preview (see {@link #planBuildingTrack}).
     *
     * @param from         the tile the path starts from
     * @param track        the tiles of the path
     * @param trackBuilder TrackBuilder
     */
    private MoveStatus layAlongPath(IntPoint2D from, List<IntPoint2D> track, TrackBuilder trackBuilder) {
        IntPoint2D oldPosition = requireOnMap(from);

        if (!TileTransition.checkValidity(oldPosition, track.getFirst())) {
            throw new IllegalStateException(oldPosition + " and " + track.getFirst().toString());
        }

        MoveStatus status = null;
        int piecesOfNewTrack = 0;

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
            MoveStatus moveFailed = MoveStatus.fail(Messages.text("track.exists"));
            setCursorMessage(moveFailed.getMessage());

            return moveFailed;
        }

        isBuildTrackSuccessful = true;

        // Report track that has actually been built.
        if (trackBuilder != null && status.isSuccess()) {
            if (settings.mode() == BuildMode.BUILD_TRACK) {
                trackChanges.accept(TrackChange.BUILT);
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
            plan(move);
        }
        return status;
    }

    /**
     * Proposes a track move and adds its price, which is the price the server charges for it
     * after the steps before it.
     *
     * @param move a track move
     */
    private void plan(Move move) {
        plannedPrice = plannedPrice.plus(TrackCharges.priceOf(move, preview));
        propose(move);
    }

    /**
     * Shows the price of the plan at the cursor.
     */
    private void showPrice() {
        long total = plannedPrice.total().amount();
        String message = total < 0
                ? Messages.text("track.refund", MoneyFormatter.format(Money.opposite(plannedPrice.total())))
                : Messages.text("track.cost", MoneyFormatter.format(plannedPrice.total()));
        if (!plannedPrice.rightOfWay().equals(Money.ZERO)) {
            message = Messages.text("track.with_right_of_way", message,
                    MoneyFormatter.format(plannedPrice.rightOfWay()));
        }
        setCursorMessage(message);
        priceShown = true;
    }

    /**
     * Forgets the price of the plan and, if it is shown at the cursor, removes it there.
     */
    private void clearPrice() {
        plannedPrice = TrackCharges.Price.ZERO;
        if (priceShown) {
            setCursorMessage("");
        }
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
     * Reports the message to show at the cursor.
     *
     * @param s the message, or {@code null} or empty for none
     */
    private void setCursorMessage(String s) {
        priceShown = false;
        cursorMessages.accept(s);
    }

    /**
     * Plans track from one tile to another. The search may take several {@link #update()}
     * calls; the track is shown once it is found.
     *
     * @param from the tile the track starts at, usually the cursor tile
     * @param to the tile the track goes to
     */
    public void setProposedTrack(IntPoint2D from, IntPoint2D to) {

        assert settings.mode() != BuildMode.INSPECT;
        assert settings.mode() != BuildMode.BUILD_STATION;
        buildNewTrack = settings.mode() == BuildMode.BUILD_TRACK;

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
        clearPrice();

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
    }

    /**
     * Sets the visible.
     * @param show the show
     */
    private void setVisible(boolean show) {
        if (show == visible) {
            return;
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
            setCursorMessage(Messages.text("track.no_path"));
            return;
        }

        if (result == PathFinderStatus.PATH_FOUND) {
            if (buildNewTrack) {
                builtTrack = trackPathFinder.pathAsPoints();
                if (layAlongPath(startPoint, builtTrack).isSuccess()) {
                    showPrice();
                }
            } else {
                boolean okSoFar = true;
                path = pathOnTrackFinder.pathAsVectors();
                BuildMode mode = getBuildMode();

                IntPoint2D location = new IntPoint2D(startPoint);
                Player fp = gameSession.getPlayer();
                for (TileTransition v : path) {
                    Optional<String> refusal = switch (mode) {
                        case REMOVE_TRACK -> previewRemoval(location, v, fp);
                        case UPGRADE_TRACK -> previewUpgrade(location, v, fp);
                        default -> throw new IllegalStateException(mode.toString());
                    };
                    if (refusal.isPresent()) {
                        okSoFar = false;
                        setCursorMessage(refusal.get());
                    }
                    location = IntPoint2D.add(location, v.getD());
                }
                startPoint = new IntPoint2D(location);
                isBuildTrackSuccessful = okSoFar;
                if (okSoFar) {
                    showPrice();
                }
            }
            show();
        }
    }

    /**
     * Shows the removal of a track section in the preview.
     *
     * @param from the tile at which the section starts
     * @param direction the direction to the other tile
     * @param owner the player who removes the track
     * @return the reason why the track rules refuse the removal, or empty
     */
    private Optional<String> previewRemoval(IntPoint2D from, TileTransition direction, Player owner) {
        try {
            return proposeIfAllowed(TrackMoves.removeTrack(from, direction, preview, owner));
        } catch (NoTrackException | IllegalStateException e) {
            logger.error(e, "Could not generate track removal move.");
            return Optional.empty();
        }
    }

    /**
     * Shows the upgrade of a track section in the preview, on the same tiles that building
     * upgrades.
     *
     * @param from the tile at which the section starts
     * @param direction the direction to the other tile
     * @param owner the player who upgrades the track
     * @return the reason why the section cannot be upgraded, or empty
     */
    private Optional<String> previewUpgrade(IntPoint2D from, TileTransition direction, Player owner) {
        BuildTrackStrategy strategy = getBuildTrackStrategy();
        Optional<String> refusal = strategy.checkSection(preview, from, direction);
        if (refusal.isPresent()) {
            return refusal;
        }
        BuildTrackStrategy.SectionTrackTypes types = strategy.getSectionRules(preview, from, direction);
        for (TrackUpgrades.Upgrade upgrade : TrackUpgrades.ofSection(preview, owner, from, direction, types)) {
            try {
                Optional<String> refused = proposeIfAllowed(TrackMoves.upgradeTrack(upgrade.location(),
                        unmodifiableWorld.getTrackType(upgrade.trackTypeId()), preview, owner));
                if (refused.isPresent()) {
                    refusal = refused;
                }
            } catch (NoTrackException | IllegalStateException e) {
                logger.error(e, "Could not generate track upgrade move.");
            }
        }
        return refusal;
    }

    /**
     * Shows a change in the preview if the track rules allow it.
     *
     * @param move the change
     * @return the reason why the rules refuse it, or empty
     */
    private Optional<String> proposeIfAllowed(Move move) {
        MoveStatus status = move.applicable(preview);
        if (!status.isSuccess()) {
            return Optional.of(status.getMessage());
        }
        plan(move);
        return Optional.empty();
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
        return settings.mode();
    }

    /**
     * Builds the planned track in the real world.
     *
     * @param from the tile the planned track starts at, usually the cursor tile
     * @param trackBuilder builds the track
     * @return the tile the cursor moves to: the end of the track if it was built, otherwise
     *         {@code from}
     */
    public IntPoint2D buildPlanned(IntPoint2D from, TrackBuilder trackBuilder) {
        IntPoint2D actPoint = requireOnMap(from);

        if (buildNewTrack) {
            if (!builtTrack.isEmpty()) {
                MoveStatus status = layAlongPath(actPoint, builtTrack, trackBuilder);

                // Note, reset() will have been called if moveStatus.success == false
                if (status.isSuccess()) {
                    actPoint = builtTrack.getLast();
                    builtTrack = new ArrayList<>();
                }
            }
        } else {
            MoveStatus status = trackBuilder.buildTrack(actPoint, path);

            if (status.isSuccess()) {
                actPoint = targetPoint;
                setCursorMessage("");
                if (BuildMode.REMOVE_TRACK == getBuildMode()) {
                    trackChanges.accept(TrackChange.REMOVED);
                } else {
                    trackChanges.accept(TrackChange.BUILT);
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