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

import freerails.util.graph.Graph;
import org.junit.jupiter.api.Assertions;


/**
 * Checks the estimates of track explorers.
 */
public final class EstimateAssertions {

    /**
     * Prevents instantiation of this helper class.
     */
    private EstimateAssertions() {
    }

    /**
     * Asserts that an explorer's estimate to a target is zero at the target and consistent: along
     * every edge from the given positions it drops by no more than the edge's cost. Together this
     * makes it admissible.
     *
     * @param explorer the explorer
     * @param positions encoded positions whose edges are checked
     * @param target encoded target position
     * @return the number of edges checked
     */
    public static int assertConsistent(Graph explorer, Iterable<Integer> positions, int target) {
        Assertions.assertEquals(0, explorer.estimateCost(target, target));
        int[] edges = {0};
        for (int position : positions) {
            long here = explorer.estimateCost(position, target);
            explorer.forEachEdge(position, (to, cost) -> {
                long there = explorer.estimateCost(to, target);
                Assertions.assertTrue(here <= cost + there,
                        "estimate drops from " + here + " by more than edge cost " + cost + " to " + there);
                edges[0]++;
            });
        }
        return edges[0];
    }
}
