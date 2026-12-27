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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Random;

/**
 * A small directed graph for path finder tests, built from an edge list. It counts the edges that
 * a search explores and calculates shortest path costs with a plain reference Dijkstra.
 */
final class TestGraph implements Graph {

    private final Map<Integer, List<int[]>> edges = new HashMap<>();
    private long exploredEdges;
    /** Side length of a grid whose estimate is the grid distance, or 0 for no estimate. */
    private int gridSizeForEstimate;

    /**
     * Adds an edge in one direction.
     *
     * @param from source vertex
     * @param to target vertex
     * @param cost edge cost
     * @return this graph
     */
    TestGraph oneWay(int from, int to, int cost) {
        edges.computeIfAbsent(from, v -> new ArrayList<>()).add(new int[]{to, cost});
        edges.computeIfAbsent(to, v -> new ArrayList<>());
        return this;
    }

    /**
     * Adds an edge in both directions with the same cost.
     *
     * @param a one vertex
     * @param b the other vertex
     * @param cost edge cost
     * @return this graph
     */
    TestGraph twoWay(int a, int b, int cost) {
        return oneWay(a, b, cost).oneWay(b, a, cost);
    }

    /**
     * Creates a random symmetric graph.
     *
     * @param random source of randomness
     * @param vertices number of vertices, numbered from 0
     * @param edgeCount number of two-way edges
     * @param maxCost largest edge cost
     * @return the graph
     */
    static TestGraph randomSymmetric(Random random, int vertices, int edgeCount, int maxCost) {
        TestGraph graph = new TestGraph();
        for (int v = 0; v < vertices; v++) {
            graph.edges.computeIfAbsent(v, x -> new ArrayList<>());
        }
        for (int i = 0; i < edgeCount; i++) {
            int a = random.nextInt(vertices);
            int b = random.nextInt(vertices);
            if (a != b) {
                graph.twoWay(a, b, 1 + random.nextInt(maxCost));
            }
        }
        return graph;
    }

    /**
     * Creates a square grid with two-way edges of cost 1 between neighbors; vertex
     * {@code y * size + x}.
     *
     * @param size number of vertices along each side
     * @return the graph
     */
    static TestGraph grid(int size) {
        TestGraph graph = new TestGraph();
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                int v = y * size + x;
                if (x + 1 < size) {
                    graph.twoWay(v, v + 1, 1);
                }
                if (y + 1 < size) {
                    graph.twoWay(v, v + size, 1);
                }
            }
        }
        return graph;
    }

    /**
     * Creates a square grid with two-way edges of random cost of at least 1 between neighbors;
     * vertex {@code y * size + x}. Its estimate is the grid distance, which is admissible and
     * consistent because every step costs at least 1.
     *
     * @param random source of randomness
     * @param size number of vertices along each side
     * @param maxCost largest edge cost
     * @return the graph
     */
    static TestGraph gridWithEstimate(Random random, int size, int maxCost) {
        TestGraph graph = new TestGraph();
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                int v = y * size + x;
                if (x + 1 < size) {
                    graph.twoWay(v, v + 1, 1 + random.nextInt(maxCost));
                }
                if (y + 1 < size) {
                    graph.twoWay(v, v + size, 1 + random.nextInt(maxCost));
                }
            }
        }
        graph.gridSizeForEstimate = size;
        return graph;
    }

    /**
     * Turns the estimate off, so searches on this graph are plain Dijkstra.
     *
     * @return this graph
     */
    TestGraph withoutEstimate() {
        gridSizeForEstimate = 0;
        return this;
    }

    /**
     * Returns the cost of the edge from one vertex to another.
     *
     * @param from source vertex
     * @param to target vertex
     * @return the cheapest edge cost, or -1 if there is no such edge
     */
    int edgeCost(int from, int to) {
        int best = -1;
        for (int[] edge : edges.getOrDefault(from, List.of())) {
            if (edge[0] == to && (best == -1 || edge[1] < best)) {
                best = edge[1];
            }
        }
        return best;
    }

    /**
     * Returns the cost of a path found by a path finder, which leaves out the start: the cheapest
     * start with an edge to the first vertex is used.
     *
     * @param starts the start vertices
     * @param path the path without its start
     * @return the path cost
     * @throws AssertionError if the path does not follow edges of this graph
     */
    long pathCost(int[] starts, List<Integer> path) {
        long best = -1;
        for (int start : starts) {
            int first = edgeCost(start, path.getFirst());
            if (first >= 0 && (best == -1 || first < best)) {
                best = first;
            }
        }
        if (best < 0) {
            throw new AssertionError("No start leads to " + path.getFirst());
        }
        long cost = best;
        for (int i = 0; i + 1 < path.size(); i++) {
            int step = edgeCost(path.get(i), path.get(i + 1));
            if (step < 0) {
                throw new AssertionError("No edge from " + path.get(i) + " to " + path.get(i + 1));
            }
            cost += step;
        }
        return cost;
    }

    /**
     * Calculates the cheapest cost from any start to any target along the edges' direction.
     *
     * @param starts the start vertices
     * @param targets the target vertices
     * @return the cheapest cost, or -1 if no target can be reached
     */
    long shortestCost(int[] starts, int[] targets) {
        Map<Integer, Long> distance = new HashMap<>();
        PriorityQueue<long[]> queue = new PriorityQueue<>(Comparator.comparingLong(entry -> entry[0]));
        for (int start : starts) {
            distance.put(start, 0L);
            queue.add(new long[]{0, start});
        }
        while (!queue.isEmpty()) {
            long[] entry = queue.poll();
            int vertex = (int) entry[1];
            if (entry[0] > distance.get(vertex)) {
                continue;
            }
            if (Arrays.stream(targets).anyMatch(t -> t == vertex)) {
                return entry[0];
            }
            for (int[] edge : edges.getOrDefault(vertex, List.of())) {
                long next = entry[0] + edge[1];
                if (next < distance.getOrDefault(edge[0], Long.MAX_VALUE)) {
                    distance.put(edge[0], next);
                    queue.add(new long[]{next, edge[0]});
                }
            }
        }
        return -1;
    }

    /**
     * Returns how many edges searches have explored since the graph was created.
     *
     * @return number of explored edges
     */
    long exploredEdges() {
        return exploredEdges;
    }

@Override
public void forEachEdge(int vertex, EdgeConsumer consumer) {
    for (int[] edge : edges.getOrDefault(vertex, List.of())) {
        exploredEdges++;
        consumer.accept(edge[0], edge[1]);
    }
}

@Override
public long estimateCost(int from, int to) {
        if (gridSizeForEstimate == 0) {
            return 0;
        }
        int size = gridSizeForEstimate;
        return Math.abs(from % size - to % size) + Math.abs(from / size - to / size);
    }
}
