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

package freerails.util.graph;

/**
 * A directed graph whose vertices are encoded as integers, so that no vertex objects need to be
 * created. Edge costs must not be negative.
 */
public interface Graph {

    /**
     * Reports every outgoing edge of a vertex to a consumer, in a fixed order. The consumer must
     * not call back into this graph.
     *
     * @param vertex the vertex
     * @param consumer receives each edge's far end and cost
     */
    void forEachEdge(int vertex, EdgeConsumer consumer);

    /**
     * Estimates the cost of the cheapest path between two vertices, which lets a path search
     * explore fewer vertices. The estimate must never exceed the true cost (it is admissible), and
     * it must not drop by more than an edge's cost from one end of the edge to the other (it is
     * consistent). The default, {@code 0}, meets both conditions.
     *
     * @param from the vertex to estimate from
     * @param to the vertex to estimate to
     * @return the estimate, not negative
     */
    default long estimateCost(int from, int to) {
        return 0;
    }
}
