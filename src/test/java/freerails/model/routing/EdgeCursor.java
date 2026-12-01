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

import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;

/**
 * Steps through the edges of one vertex of a graph at a time, so tests can check them in order.
 */
public final class EdgeCursor {

    private final Graph graph;
    private final List<int[]> edges = new ArrayList<>();
    private int index = -1;

    /**
     * Creates a cursor over a graph.
     *
     * @param graph the graph
     */
    public EdgeCursor(Graph graph) {
        this.graph = graph;
    }

    /**
     * Selects a vertex and collects its edges.
     *
     * @param vertex the vertex
     */
    public void setPosition(int vertex) {
        edges.clear();
        index = -1;
        graph.forEachEdge(vertex, (to, cost) -> edges.add(new int[]{to, cost}));
    }

    /**
     * Tests whether another edge remains.
     *
     * @return {@code true} if one does
     */
    public boolean hasNextEdge() {
        return index + 1 < edges.size();
    }

    /**
     * Selects the next edge.
     *
     * @throws NoSuchElementException if no edge remains
     */
    public void nextEdge() {
        if (!hasNextEdge()) {
            throw new NoSuchElementException();
        }
        index++;
    }

    /**
     * Returns the far end of the selected edge.
     *
     * @return encoded vertex
     */
    public int getVertexConnectedByEdge() {
        return edges.get(index)[0];
    }

    /**
     * Returns the cost of the selected edge.
     *
     * @return the cost
     */
    public int getEdgeCost() {
        return edges.get(index)[1];
    }
}
