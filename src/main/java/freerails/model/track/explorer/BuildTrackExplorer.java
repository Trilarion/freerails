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

package freerails.model.track.explorer;

import freerails.model.economy.Money;
import freerails.model.map.PositionOnTrack;
import freerails.model.player.Player;
import freerails.model.world.TerrainTile;
import freerails.model.map.TileTransition;
import freerails.model.track.BuildTrackStrategy;
import freerails.model.track.TrackConfiguration;
import freerails.model.track.TrackPiece;
import freerails.model.track.TrackType;
import freerails.model.world.UnmodifiableWorld;
import freerails.util.geometry.IntPoint2D;
import freerails.util.graph.EdgeConsumer;
import freerails.util.graph.Graph;
import freerails.model.map.MapConstants;

import java.util.Objects;

/**
 * The graph of track that a player could build: from an encoded {@link PositionOnTrack}, an edge
 * leads to each neighboring tile that track can legally be built or followed to. Edges are
 * reported in direction order, from north clockwise. An edge costs its length, plus, unless it
 * follows existing track, the track's purchase, terrain, and fixed costs.
 */
public class BuildTrackExplorer implements Graph {

    /** Preserves existing track pricing when distances are expressed in model units. */
    private static final double TRACK_COST_PER_MODEL_UNIT = 0.3d;
    /** Cost of each model unit of track length, whether new or existing; the same as standard track. */
    private static final int DISTANCE_COST = 10000;

    private final UnmodifiableWorld world;
    private final Player player;
    private BuildTrackStrategy buildTrackStrategy;

    /**
     * Creates the graph of track that a player could build, with the default build strategy.
     *
     * @param world the world to build in
     * @param player the player who builds
     */
    public BuildTrackExplorer(UnmodifiableWorld world, Player player) {
        this.world = world;
        this.player = player;
        buildTrackStrategy = BuildTrackStrategy.getDefault(world);
    }

    /**
     * Sets the strategy that chooses the track type for each terrain.
     *
     * @param buildTrackStrategy the strategy
     */
    public void setBuildTrackStrategy(BuildTrackStrategy buildTrackStrategy) {
        this.buildTrackStrategy = Objects.requireNonNull(buildTrackStrategy);
    }

    /**
     * Reports an edge for each direction in which track can be built or followed from a position,
     * from north clockwise.
     *
     * @param vertex encoded position
     * @param consumer receives each edge's far end and cost
     */
    @Override
    public void forEachEdge(int vertex, EdgeConsumer consumer) {
        PositionOnTrack position = new PositionOnTrack(vertex);
        for (int direction = 0; direction < 8; direction++) {
            long cost = edgeCost(position, direction);
            if (cost >= 0) {
                TileTransition step = TileTransition.getInstance(direction);
                PositionOnTrack next = new PositionOnTrack(IntPoint2D.add(position.getLocation(), step.getD()), step);
                consumer.accept(next.toInt(), (int) Math.min(cost, Integer.MAX_VALUE));
            }
        }
    }

    /**
     * Estimates the remaining cost as the grid distance between the two tiles, with each step
     * costing only its distance part, which every edge costs at least; see {@link GridDistance}.
     *
     * @param from encoded track position to estimate from
     * @param to encoded track position to estimate to
     * @return the estimate
     */
    @Override
    public long estimateCost(int from, int to) {
        return GridDistance.estimate(from, to, Math.round(DISTANCE_COST * GridDistance.straightLength()),
                Math.round(DISTANCE_COST * GridDistance.diagonalLength()));
    }

    /**
     * Returns the cost of building or following track from a position in a direction.
     *
     * @param position the position
     * @param directionId the direction's ID
     * @return the cost, or {@code -1} if no track can be built or followed that way
     */
    private long edgeCost(PositionOnTrack position, int directionId) {
        Boolean existingTrack = followsExistingTrack(position, directionId);
        if (existingTrack == null) {
            return -1;
        }
        TileTransition edgeDirection = TileTransition.getInstance(directionId);
        double length = edgeDirection.getLength();
        long cost = Math.round(DISTANCE_COST * length);
        if (existingTrack) {
            return cost;
        }

        IntPoint2D tileA = position.getLocation();
        IntPoint2D tileB = IntPoint2D.add(tileA, edgeDirection.getD());
        TrackType ruleA = getAppropriateTrackType(tileA);
        TrackType ruleB = getAppropriateTrackType(tileB);

        Money purchaseCost = Money.add(ruleA.getPurchasingPrice(), ruleB.getPurchasingPrice());
        long purchaseScale = Math.round(length * TRACK_COST_PER_MODEL_UNIT);
        cost += Money.multiply(purchaseCost, purchaseScale).amount();

        Money terrainCost = Money.add(
                world.getTerrain(world.getTile(tileA).terrainTypeId()).getTrackConstructionCostPerMile(),
                world.getTerrain(world.getTile(tileB).terrainTypeId()).getTrackConstructionCostPerMile());
        cost += Money.multiply(terrainCost, purchaseScale).amount();

        // Add the fixed cost of tile A if it gets a track type it does not have yet, as
        // TrackCosts charges it when the track is built.
        TrackPiece trackPiece = world.getTile(tileA).trackPiece();
        if (trackPiece == null || !trackPiece.trackType().equals(ruleA)) {
            assert trackPiece == null || !trackPiece.trackType().isStation(); // We shouldn't be upgrading a station.
            long fixedCostScale = Math.round(MapConstants.MODEL_UNITS_PER_TILE * TRACK_COST_PER_MODEL_UNIT);
            cost += Money.multiply(ruleA.getFixedCost(), fixedCostScale).amount();
        }
        return cost;
    }

    /**
     * Checks whether track can be built or followed from a position in a direction.
     *
     * @param position the position
     * @param directionId the direction's ID
     * @return {@code null} if not, {@code true} if the edge follows existing track, and
     *         {@code false} if track has to be built
     */
    private Boolean followsExistingTrack(PositionOnTrack position, int directionId) {
        // Check that we are not doubling back on ourselves.
        TileTransition opposite2current = position.getComingFrom().getOpposite();
        IntPoint2D currentP = position.getLocation();
        int directionWeCameFrom = opposite2current.getID();
        int directionWeCameFromPlus = (directionWeCameFrom + 1) % 8;
        int directionWeCameFromMinus = (directionWeCameFrom + 7) % 8;

        if (directionId == directionWeCameFrom || directionId == directionWeCameFromPlus
                || directionId == directionWeCameFromMinus) {
            return null;
        }

        // Check that we are not going off the map.
        TileTransition directionOfNextTile = TileTransition.getInstance(directionId);
        IntPoint2D newP = IntPoint2D.add(currentP, directionOfNextTile.getD());
        if (!world.boundsContain(newP)) {
            return null;
        }

        // Check track ownership on both tiles with the rule the track moves use.
        final TerrainTile nextTile = world.getTile(newP);
        if (!mayAddConnection(world.getTile(currentP).trackPiece(), directionOfNextTile)
                || !mayAddConnection(nextTile.trackPiece(), directionOfNextTile.getOpposite())) {
            return null;
        }

        TrackType ruleForNextTile = getAppropriateTrackType(newP);
        if (null == ruleForNextTile) {
            return null; // We can't build track on the tile.
        }
        TrackType ruleForLastTile = getAppropriateTrackType(currentP);
        if (null == ruleForLastTile) {
            return null; // We can't build track on the tile.
        }

        TrackPiece currentTileTrackPiece = world.getTile(currentP).trackPiece();
        TrackPiece nextTileTrackPiece = nextTile.trackPiece();
        if (currentTileTrackPiece == null || nextTileTrackPiece == null) {
            // Track has to be built on at least one of the tiles.
            return false;
        }

        // Check for illegal track configurations on the tile we are leaving.
        TrackConfiguration trackAlreadyPresent1 = currentTileTrackPiece.trackConfiguration();
        TileTransition goingTo = TileTransition.getInstance(directionId);
        TrackConfiguration fromConfig = TrackConfiguration.add(trackAlreadyPresent1, opposite2current);
        fromConfig = TrackConfiguration.add(fromConfig, goingTo);
        if (!ruleForLastTile.trackPieceIsLegal(fromConfig)) {
            return null;
        }

        // Check for diagonal conflicts.
        if (directionOfNextTile.isDiagonal()) {
            int y2check = currentP.y() + directionOfNextTile.deltaY;

            // We did a bounds check above.
            assert world.boundsContain(new IntPoint2D(currentP.x(), y2check));

            TrackPiece trackPiece = world.getTile(new IntPoint2D(currentP.x(), y2check)).trackPiece();
            if (trackPiece != null) {
                TrackConfiguration configToCheck = trackPiece.trackConfiguration();
                TileTransition vectorToCheck = TileTransition.getInstance(
                        new IntPoint2D(directionOfNextTile.deltaX, -directionOfNextTile.deltaY));
                if (configToCheck.contains(vectorToCheck)) {
                    // then we have a diagonal conflict.
                    return null;
                }
            }
        }

        // Check for illegal track configurations on the tile we are entering.
        TileTransition goingBack = goingTo.getOpposite();
        TrackConfiguration fromConfig2 = TrackConfiguration.add(nextTileTrackPiece.trackConfiguration(), goingBack);
        if (!ruleForNextTile.trackPieceIsLegal(fromConfig2)) {
            return null;
        }

        // A path that uses existing track is cheaper to build.
        return trackAlreadyPresent1.contains(goingTo);
    }

    /**
     * Returns whether the player may build the supplied connection on a tile's
     * track. Building on an empty tile, or along a connection that already exists,
     * changes no existing track.
     *
     * @param trackPiece the tile's track, or {@code null}
     * @param direction the connection to build
     * @return true if the track rules allow the connection
     */
    private boolean mayAddConnection(TrackPiece trackPiece, TileTransition direction) {
        if (trackPiece == null || trackPiece.trackConfiguration().contains(direction)) {
            return true;
        }
        return world.getRules()
                .checkTrackChange(player.getId(), trackPiece, trackPiece.withConnection(direction))
                .isEmpty();
    }

    /**
     * Selects the track type for a tile from its existing piece or the
     * configured terrain rule.
     *
     * @param p tile coordinate
     * @return applicable track type, or {@code null} if none can be built there
     */
    private TrackType getAppropriateTrackType(IntPoint2D p) {
        final TerrainTile tile = world.getTile(p);
        TrackType type;
        if (!tile.hasTrack()) {
            int terrainTypeID = tile.terrainTypeId();
            int trackRuleID = buildTrackStrategy.getRule(terrainTypeID);
            if (trackRuleID == -1) {
                return null; // Can't build on this terrain!
            }
            // rule = (TrackRule) world.get(SharedKey.TrackRules, trackRuleID);
            type = world.getTrackType(trackRuleID);
        } else {
            type = tile.trackPiece().trackType();
        }
        return type;
    }

}
