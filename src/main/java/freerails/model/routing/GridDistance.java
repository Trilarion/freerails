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
import freerails.util.geometry.IntPoint2D;

/**
 * Estimates path costs between tiles of the eight-direction track grid, for the explorers'
 * {@link freerails.util.graph.Graph#estimateCost estimates}.
 */
public final class GridDistance {

    /**
     * Prevents instantiation of this utility class.
     */
    private GridDistance() {
    }

    /**
     * Returns the cost of the cheapest way between two encoded track positions on an open grid
     * where every straight step costs {@code straightCost} and every diagonal step costs
     * {@code diagonalCost}. As long as every edge costs at least as much as its step and
     * {@code diagonalCost <= 2 * straightCost}, this is an admissible and consistent estimate.
     *
     * @param from encoded track position
     * @param to encoded track position
     * @param straightCost least cost of a straight step
     * @param diagonalCost least cost of a diagonal step
     * @return the estimate
     */
    public static long estimate(int from, int to, long straightCost, long diagonalCost) {
        IntPoint2D a = new PositionOnTrack(from).getLocation();
        IntPoint2D b = new PositionOnTrack(to).getLocation();
        long dx = Math.abs(a.x() - b.x());
        long dy = Math.abs(a.y() - b.y());
        long diagonalSteps = Math.min(dx, dy);
        long straightSteps = Math.max(dx, dy) - diagonalSteps;
        return diagonalSteps * diagonalCost + straightSteps * straightCost;
    }

    /**
     * Returns the length of a straight step between tiles.
     *
     * @return straight step length
     */
    public static double straightLength() {
        return TileTransition.NORTH.getLength();
    }

    /**
     * Returns the length of a diagonal step between tiles.
     *
     * @return diagonal step length
     */
    public static double diagonalLength() {
        return TileTransition.NORTH_EAST.getLength();
    }
}
