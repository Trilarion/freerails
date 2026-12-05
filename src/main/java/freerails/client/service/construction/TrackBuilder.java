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

import freerails.client.ClientProperties;
import freerails.client.session.GameSession;
import freerails.client.ModelRootProperty;
import freerails.client.session.MoveExecutor;
import freerails.move.generator.BuildTrackMoveGenerator;
import freerails.move.MoveGenerator;
import freerails.move.generator.RemoveTrackMoveGenerator;
import freerails.move.generator.UpgradeTrackMoveGenerator;
import freerails.util.geometry.IntPoint2D;
import freerails.model.world.UnmodifiableWorld;
import freerails.model.player.Player;
import freerails.model.map.TileTransition;
import freerails.model.construction.BuildTrackStrategy;
import freerails.model.construction.PlacementRules;
import freerails.move.MoveStatus;

import java.util.Objects;
import java.util.Optional;

/**
 * Provides methods that generate moves that build, upgrade, and remove track.
 */
public class TrackBuilder {

    private final ClientProperties properties;
    private final MoveExecutor executor;

    /**
     * Creates a track move producer instance.
     *
     * @param executor executes the generated moves and provides the world and player
     * @param properties the client properties that hold the build strategy and build mode
     */
    public TrackBuilder(MoveExecutor executor, ClientProperties properties) {
        this.executor = Objects.requireNonNull(executor);
        this.properties = Objects.requireNonNull(properties);
        setBuildTrackStrategy(BuildTrackStrategy.getDefault(executor.getWorld()));
    }

    /**
     * Creates a track move producer instance.
     *
     * @param gameSession the loaded game, used as move executor and for its client properties
     */
    public TrackBuilder(GameSession gameSession) {
        this(gameSession, gameSession.getProperties());
    }

    /**
     * Builds the track.
     *
     * @param from the map coordinate
     * @param path the path parameter
     * @return the track produced by this method
     */
    public MoveStatus buildTrack(IntPoint2D from, TileTransition[] path) {
        MoveStatus returnValue = MoveStatus.OK;
        int x = from.x();
        int y = from.y();
        for (TileTransition aPath : path) {

            returnValue = buildTrack(new IntPoint2D(x, y), aPath);
            x += aPath.deltaX;
            y += aPath.deltaY;
            if (!returnValue.isSuccess()) {
                return returnValue;
            }
        }
        return returnValue;
    }

    /**
     * Builds the track.
     *
     * @param from the map coordinate
     * @param trackVector the track vector parameter
     * @return the track produced by this method
     */
    public MoveStatus buildTrack(IntPoint2D from, TileTransition trackVector) {

        UnmodifiableWorld world = executor.getWorld();
        Player player = executor.getPlayer();
        switch (getBuildMode()) {
            case INSPECT: {
                return MoveStatus.OK;
            }
            case REMOVE_TRACK: {
                return send(new RemoveTrackMoveGenerator(from, trackVector, player));
            }
            case BUILD_TRACK:
            case UPGRADE_TRACK:
                /*
                 * Do nothing yet since we need to work out what type of track to
                 * build.
                 */
                break;
        }
        assert getBuildMode() == BuildMode.BUILD_TRACK || getBuildMode() == BuildMode.UPGRADE_TRACK;

        BuildTrackStrategy strategy = getBuildTrackStrategy();
        Optional<String> unbuildable = strategy.checkSection(world, from, trackVector);
        if (unbuildable.isPresent()) {
            return MoveStatus.fail(unbuildable.get());
        }
        BuildTrackStrategy.SectionTrackTypes trackTypes = strategy.getSectionRules(world, from, trackVector);

        switch (getBuildMode()) {
            case UPGRADE_TRACK: {
                // Upgrade the tiles if necessary; stations and other players' track are never upgraded.
                if (PlacementRules.shouldUpgradeTrack(world, player, from, trackTypes.fromTrackTypeId())) {
                    MoveStatus status = upgradeTrack(from, trackTypes.fromTrackTypeId());
                    if (!status.isSuccess()) {
                        return status;
                    }
                }
                IntPoint2D point = IntPoint2D.add(from, trackVector.getD());
                if (PlacementRules.shouldUpgradeTrack(world, player, point, trackTypes.toTrackTypeId())) {
                    MoveStatus status = upgradeTrack(point, trackTypes.toTrackTypeId());
                    if (!status.isSuccess()) {
                        return status;
                    }
                }
                return MoveStatus.OK;
            }
            case BUILD_TRACK: {
                return send(new BuildTrackMoveGenerator(
                        from, trackVector, trackTypes.fromTrackTypeId(), trackTypes.toTrackTypeId(), player));
            }
            default:
                throw new IllegalArgumentException(String.valueOf(getBuildMode()));
        }
    }

    /**
     * Creates and submits the move that upgrades track at the specified point.
     * @param point the point
     * @param trackRuleID the track rule id
     * @return the status of the submitted upgrade move
     */
    private MoveStatus upgradeTrack(IntPoint2D point, int trackRuleID) {
        return send(new UpgradeTrackMoveGenerator(point, trackRuleID, executor.getPlayer()));
    }

    /**
     * Returns the track builder mode.
     *
     * @return the track builder mode produced by this method
     */
    public BuildMode getTrackBuilderMode() {
        return getBuildMode();
    }

    /**
     * Sets the track builder mode.
     *
     * @param buildMode the build mode parameter
     */
    public void setTrackBuilderMode(BuildMode buildMode) {
        setBuildMode(buildMode);
    }

    /**
     * Submits a track change; the server generates it, including its cost.
     * @param generator the generator of the track change
     * @return the status of the change in the local world
     */
    private MoveStatus send(MoveGenerator generator) {
        return executor.applyMoveGenerator(generator);
    }

    /**
     * Returns the build track strategy.
     * @return the build track strategy
     */
    private BuildTrackStrategy getBuildTrackStrategy() {
        return (BuildTrackStrategy) properties.getProperty(ModelRootProperty.BUILD_TRACK_STRATEGY);
    }

    /**
     * Sets the build track strategy.
     *
     * @param buildTrackStrategy the build track strategy parameter
     */
    public void setBuildTrackStrategy(BuildTrackStrategy buildTrackStrategy) {

        properties.setProperty(ModelRootProperty.BUILD_TRACK_STRATEGY, buildTrackStrategy);
    }

    /**
     * Returns the build mode.
     *
     * @return the build mode produced by this method
     */
    private BuildMode getBuildMode() {
        return (BuildMode) properties.getProperty(ModelRootProperty.TRACK_BUILDER_MODE);
    }

    /**
     * Sets the build mode.
     *
     * @param buildMode the build mode parameter
     */
    private void setBuildMode(BuildMode buildMode) {
        properties.setProperty(ModelRootProperty.TRACK_BUILDER_MODE, buildMode);
    }

}
