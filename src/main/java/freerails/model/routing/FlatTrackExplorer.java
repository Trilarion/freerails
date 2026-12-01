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

package freerails.model.routing;

import freerails.model.map.PositionOnTrack;
import freerails.model.map.TileTransition;
import freerails.model.track.NoTrackException;
import freerails.model.track.TrackConfiguration;
import freerails.model.track.TrackPiece;
import freerails.model.world.UnmodifiableWorld;
import freerails.util.geometry.IntPoint2D;
import freerails.util.graph.EdgeConsumer;
import freerails.util.graph.Graph;
import freerails.model.map.GridDistance;

import java.util.ArrayList;
import java.util.List;

/**
 * The graph of existing track: from an encoded {@link PositionOnTrack}, an edge leads along each
 * connection of the tile's track to the neighboring tile. The edges are reported clockwise,
 * starting 45 degrees clockwise from the way back and ending with the way back. An edge costs its
 * length.
 */
public class FlatTrackExplorer implements Graph {

    private final UnmodifiableWorld world;

    /**
     * Creates the graph of a world's existing track.
     *
     * @param world the world
     */
    public FlatTrackExplorer(UnmodifiableWorld world) {
        this.world = world;
    }

    /**
     * Returns the possible positions at a tile with track: one for each connection of its track,
     * heading from that connection towards the center of the tile.
     *
     * @param world world containing the track
     * @param location the tile
     * @return the positions, in direction order
     */
    public static PositionOnTrack[] getPossiblePositions(UnmodifiableWorld world, IntPoint2D location) {
        TrackConfiguration conf = world.getTile(location).trackPiece().trackConfiguration();
        List<PositionOnTrack> positions = new ArrayList<>();
        for (TileTransition vector : TileTransition.getTransitions()) {
            if (conf.contains(vector.get8bitTemplate())) {
                positions.add(new PositionOnTrack(location, vector.getOpposite()));
            }
        }
        return positions.toArray(new PositionOnTrack[0]);
    }

    /**
     * Returns the first move from a position along existing track: the first of the edges in
     * {@link #forEachEdge} order.
     *
     * @param world world containing the track
     * @param position the position
     * @return the position after the move
     * @throws NoTrackException if there is no track at the position
     * @throws IllegalStateException if the track at the position has no connection
     */
    public static PositionOnTrack firstStep(UnmodifiableWorld world, PositionOnTrack position) throws NoTrackException {
        TrackPiece trackPiece = world.getTile(position.getLocation()).trackPiece();
        if (trackPiece == null) {
            throw new NoTrackException(position.toString());
        }
        List<TileTransition> directions = directions(trackPiece.trackConfiguration(), position);
        if (directions.isEmpty()) {
            throw new IllegalStateException("The track at " + position + " has no connection.");
        }
        return step(position, directions.getFirst());
    }

    /**
     * Reports an edge for each connection of the track at a position, in the order described for
     * this class. A position without track has no edges.
     *
     * @param vertex encoded position
     * @param consumer receives each edge's far end and cost
     */
    @Override
    public void forEachEdge(int vertex, EdgeConsumer consumer) {
        PositionOnTrack position = new PositionOnTrack(vertex);
        TrackPiece trackPiece = world.getTile(position.getLocation()).trackPiece();
        if (trackPiece == null) {
            return;
        }
        for (TileTransition direction : directions(trackPiece.trackConfiguration(), position)) {
            consumer.accept(step(position, direction).toInt(), (int) Math.round(direction.getLength()));
        }
    }

    /**
     * Estimates the remaining cost as the grid distance between the two tiles, with each step
     * costing as much as its edge cost; see {@link GridDistance}.
     *
     * @param from encoded track position to estimate from
     * @param to encoded track position to estimate to
     * @return the estimate
     */
    @Override
    public long estimateCost(int from, int to) {
        return GridDistance.estimate(from, to, Math.round(GridDistance.straightLength()),
                Math.round(GridDistance.diagonalLength()));
    }

    /**
     * Lists the connections of a track configuration that a position can move along, clockwise
     * from 45 degrees past the way back up to the way back.
     *
     * @param conf the track configuration at the position
     * @param position the position
     * @return the directions to move in
     */
    private static List<TileTransition> directions(TrackConfiguration conf, PositionOnTrack position) {
        TileTransition[] vectors = TileTransition.getTransitions();
        int wayBack = position.getComingFrom().getOpposite().getID();
        List<TileTransition> directions = new ArrayList<>();
        for (int k = 1; k <= 8; k++) {
            TileTransition direction = vectors[(wayBack + k) % 8];
            if (conf.contains(direction.get8bitTemplate())) {
                directions.add(direction);
            }
        }
        return directions;
    }

    /**
     * Returns the position after moving one tile in a direction.
     *
     * @param position the position
     * @param direction the direction
     * @return the next position
     */
    private static PositionOnTrack step(PositionOnTrack position, TileTransition direction) {
        return new PositionOnTrack(IntPoint2D.add(position.getLocation(), direction.getD()), direction);
    }
}
