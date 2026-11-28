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
package freerails.model.track.explorer;

import freerails.util.graph.GraphExplorer;
import freerails.model.economy.Money;
import freerails.model.track.*;
import freerails.util.IntPoint2D;
import freerails.util.Utils;
import freerails.model.world.UnmodifiableWorld;
import freerails.model.ModelConstants;
import freerails.model.player.Player;
import freerails.model.terrain.TerrainTile;
import freerails.model.terrain.TileTransition;
import freerails.model.operations.train.PositionOnTrack;

import java.util.NoSuchElementException;

/**
 * Explores legal adjacent track placements from an encoded position. Vertex
 * values are encoded {@link PositionOnTrack} objects.
 */
public class BuildTrackExplorer implements GraphExplorer {

    private final PositionOnTrack currentBranch = new PositionOnTrack(IntPoint2D.ZERO, TileTransition.NORTH);
    private final PositionOnTrack currentPosition = new PositionOnTrack(IntPoint2D.ZERO, TileTransition.NORTH);
    private final UnmodifiableWorld world;
    private final Player player;
    private boolean beforeFirst = true;
    private int directionInt = 0;
    private BuildTrackStrategy buildTrackStrategy;
    private boolean usingExistingTrack = false;

    /**
     * Creates an explorer starting from the default map position.
     *
     * @param world world defining terrain, track, and map bounds
     * @param player player for whom track is being planned
     */
    public BuildTrackExplorer(UnmodifiableWorld world, Player player) {
        this(world, player, null);
    }

    /**
     * Creates an explorer starting at the supplied tile, or at the default
     * position when {@code start} is {@code null}.
     *
     * @param world world defining terrain, track, and map bounds
     * @param player player for whom track is being planned
     * @param start starting tile coordinate, or {@code null} for the default
     */
    public BuildTrackExplorer(UnmodifiableWorld world, Player player, IntPoint2D start) {
        this.world = world;
        this.player = player;
        PositionOnTrack pos;

        if (null == start) {
            pos = new PositionOnTrack();
        } else {
            pos = new PositionOnTrack(start, TileTransition.NORTH);
        }

        currentPosition.setValuesFromInt(pos.toInt());
        directionInt = 0;
        buildTrackStrategy = BuildTrackStrategy.getDefault(world);
    }

    /**
     * Tests whether we can build track in the direction specified by m_direction.
     * <p>
     * If we enter a tile from a given direction, the tiles we can build track
     * to depend on the following. (1) The terrain type of the surrounding tiles -
     * track can only be built on certain terrain types. (2) The direction we
     * entered the current tile from. (3) Any existing track on the current tile -
     * limits possible track configurations. (4) The terrain type of the current
     * tile - terrain type determines which track types and hence which track
     * configurations can be built.
     */
    private boolean canBuildTrack() {
        // Check that we are not doubling back on ourselves.
        TileTransition opposite2current = currentPosition.getComingFrom().getOpposite();
        IntPoint2D currentP = currentPosition.getLocation();
        int directionWeCameFrom = opposite2current.getID();
        int directionWeCameFromPlus = (directionWeCameFrom + 1) % 8;
        int directionWeCameFromMinus = (directionWeCameFrom + 7) % 8;

        if (directionInt == directionWeCameFrom || directionInt == directionWeCameFromPlus || directionInt == directionWeCameFromMinus) {
            return false;
        }

        // Check that we are not going off the map.
        TileTransition directionOfNextTile = TileTransition.getInstance(directionInt);
        IntPoint2D newP = IntPoint2D.add(currentP, directionOfNextTile.getD());

        if (!world.boundsContain(newP)) {
            return false;
        }

        TrackType ruleForNextTile;
        TrackType ruleForLastTile;

        // Determine the track rule for the next tile.
        final TerrainTile nextTile = world.getTile(newP);

        // Check track ownership on both tiles with the rule the track moves use.
        if (!mayAddConnection(world.getTile(currentP).trackPiece(), directionOfNextTile)
                || !mayAddConnection(nextTile.trackPiece(), directionOfNextTile.getOpposite())) {
            return false;
        }

        ruleForNextTile = getAppropriateTrackType(newP);

        if (null == ruleForNextTile) {
            return false; // We can't build track on the tile.
        }

        ruleForLastTile = getAppropriateTrackType(currentP);

        if (null == ruleForLastTile) {
            return false; // We can't build track on the tile.
        }
        // Determine the track rule for the current tile.
        TerrainTile currentTile = world.getTile(currentP);

        // Check for illegal track configurations.
        TrackPiece currentTileTrackPiece = currentTile.trackPiece();
        TrackPiece nextTileTrackPiece = nextTile.trackPiece();

        if (currentTileTrackPiece == null || nextTileTrackPiece == null) {
            return true;
        }

        final TrackConfiguration trackAlreadyPresent1 = currentTileTrackPiece.trackConfiguration();
        final TrackConfiguration trackAlreadyPresent2 = nextTileTrackPiece.trackConfiguration();
        TrackConfiguration fromConfig = trackAlreadyPresent1;

        fromConfig = TrackConfiguration.add(fromConfig, opposite2current);
        TileTransition goingTo = TileTransition.getInstance(directionInt);
        fromConfig = TrackConfiguration.add(fromConfig, goingTo);

        if (!ruleForLastTile.trackPieceIsLegal(fromConfig)) {
            return false;
        }

        // Check for diagonal conflicts.
        if (directionOfNextTile.isDiagonal()) {
            int y2check = currentP.y() + directionOfNextTile.deltaY;

            // We did a bounds check above.
            assert world.boundsContain(new IntPoint2D(currentP.x(), y2check));

            TerrainTile tileToCheck = world.getTile(new IntPoint2D(currentP.x(), y2check));
            TrackPiece trackPiece = tileToCheck.trackPiece();
            if (trackPiece != null) {
                TrackConfiguration configToCheck = tileToCheck.trackPiece().trackConfiguration();
                TileTransition vectorToCheck = TileTransition.getInstance(new IntPoint2D(directionOfNextTile.deltaX, -directionOfNextTile.deltaY));

                if (configToCheck.contains(vectorToCheck)) {
                    // then we have a diagonal conflict.
                    return false;
                }
            }
        }

        // Check for illegal track configurations on the tile we are entering.
        TrackConfiguration fromConfig2 = trackAlreadyPresent2;

        TileTransition goingBack = TileTransition.getInstance(directionInt).getOpposite();
        fromConfig2 = TrackConfiguration.add(fromConfig2, goingBack);

        if (!ruleForNextTile.trackPieceIsLegal(fromConfig2)) {
            return false;
        }

        /*
         * Set the using existing track. We do this because a path that uses
         * existing track is cheaper to build.
         */
        usingExistingTrack = trackAlreadyPresent1.contains(goingTo);

        return true;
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

    /**
     * {@inheritDoc}
     *
     * <p>The estimate includes edge distance, track purchase/upgrade costs,
     * and terrain track-construction costs for track that is not already present.
     *
     * @throws IllegalStateException if no edge has yet been selected
     */
    @Override
    public int getEdgeCost() {
        if (beforeFirst) {
            throw new IllegalStateException();
        }
        TileTransition edgeDirection = TileTransition.getInstance(directionInt - 1);
        double length = edgeDirection.getLength();
        final int DISTANCE_COST = 10000; // Same as the cost of standard
        // track.
        int cost = (int) Math.round(DISTANCE_COST * length);

        if (!usingExistingTrack) {
            IntPoint2D p = currentPosition.getLocation();
            IntPoint2D tileA = new IntPoint2D(p.x(), p.y());
            IntPoint2D tileB = new IntPoint2D(p.x() + edgeDirection.deltaX, p.y() + edgeDirection.deltaY);
            TrackType ruleA = getAppropriateTrackType(tileA);
            TrackType ruleB = getAppropriateTrackType(tileB);
            /*
             * If there is a station at either of the points, don't include its
             * price in the cost calculation since it has already been paid.
             * Otherwise, add the cost of building the track.
             */
            Money purchaseCost = Money.add(ruleA.getPurchasingPrice(), ruleB.getPurchasingPrice());
            long purchaseScale = Math.round(length * ModelConstants.TRACK_COST_PER_MODEL_UNIT);
            cost += Money.multiply(purchaseCost, purchaseScale).amount();

            Money terrainCost = Money.add(
                    world.getTerrain(world.getTile(tileA).terrainTypeId()).getTrackConstructionCostPerMile(),
                    world.getTerrain(world.getTile(tileB).terrainTypeId()).getTrackConstructionCostPerMile());
            cost += Money.multiply(terrainCost, purchaseScale).amount();

            // Add the one-off upgrade surcharge if the new tile type differs from the current one.
            // Legacy cost models used a dedicated fixed-cost field, but TrackType now exposes only
            // purchase and maintenance values. The maintenance value is therefore used as the closest
            // equivalent proxy for the upgrade fee while preserving the historical accounting intent.
            TerrainTile a = world.getTile(tileA);
            TrackPiece trackPiece = a.trackPiece();
            if (trackPiece != null) {
                TrackType currentRuleA = trackPiece.trackType();
                if (!currentRuleA.equals(ruleA)) {
                    assert !currentRuleA.isStation(); // We shouldn't be upgrading a station.
                    long upgradeScale = Math.round(ModelConstants.MODEL_UNITS_PER_TILE * ModelConstants.TRACK_COST_PER_MODEL_UNIT);
                    cost += Money.multiply(ruleA.getYearlyMaintenance(), upgradeScale).amount();
                }
            }
        }
        return cost;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int getPosition() {
        return currentPosition.toInt();
    }

    /**
     * Sets the current encoded position and restarts its edge scan.
     *
     * @param vertex encoded position on track
     */
    @Override
    public void setPosition(int vertex) {
        currentPosition.setValuesFromInt(vertex);
        directionInt = 0;
    }

    /**
     * {@inheritDoc}
     *
     * @throws IllegalStateException if no edge has yet been selected
     */
    @Override
    public int getVertexConnectedByEdge() {
        if (beforeFirst) {
            throw new IllegalStateException();
        }
        return currentBranch.toInt();
    }

    /**
     * Advances through directions until a legal build edge is found or all
     * eight directions have been checked.
     *
     * <p>This explorer behaves as a stateful iterator: the search cursor moves
     * forward while scanning directions, and a subsequent call to
     * {@link #nextEdge()} consumes the current selection. The mutation is
     * therefore intentional and matches the rest of the {@link GraphExplorer}
     * contract.
     *
     * @return {@code true} if a legal edge is available
     */
    @Override
    public boolean hasNextEdge() {
        while (directionInt < 8) {
            if (canBuildTrack()) {
                return true;
            }

            directionInt++;
        }

        return false;
    }

    /**
     * Moves to the destination of the currently selected edge.
     *
     * @throws IllegalStateException if no edge has yet been selected
     */
    @Override
    public void moveForward() {
        if (beforeFirst) {
            throw new IllegalStateException();
        }
        setPosition(getVertexConnectedByEdge());
    }

    /**
     * Selects the next legal outgoing track placement.
     *
     * @throws NoSuchElementException if no legal edge remains
     */
    @Override
    public void nextEdge() {
        if (!hasNextEdge()) {
            throw new NoSuchElementException();
        }
        // The direction we are moving relative to the current position.
        TileTransition direction = TileTransition.getInstance(directionInt);

        currentBranch.setComingFrom(direction);
        currentBranch.setLocation(IntPoint2D.add(currentPosition.getLocation(), direction.getD()));

        directionInt++;
        beforeFirst = false;
    }

    /**
     * Sets the terrain-to-track selection rules used by this explorer.
     *
     * @param buildTrackStrategy strategy to use; must not be {@code null}
     * @throws NullPointerException if {@code buildTrackStrategy} is null
     */
    public void setBuildTrackStrategy(BuildTrackStrategy buildTrackStrategy) {
        this.buildTrackStrategy = Utils.verifyNotNull(buildTrackStrategy);
    }
}