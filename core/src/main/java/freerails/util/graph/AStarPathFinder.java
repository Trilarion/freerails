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
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * Finds the cheapest path in a graph whose vertices are encoded as integers and whose edges are
 * reported by a {@link Graph}, with the A* algorithm. The search can run in
 * time-limited steps.
 *
 * <p>The search starts at the starts and follows the edges in their direction until it reaches
 * one of the targets. Edge costs must not be negative; path costs are added up as {@code long}.
 * The graph's {@link Graph#estimateCost estimate} of the remaining cost steers the
 * search towards the targets; with the default estimate of {@code 0} it is Dijkstra's algorithm.
 * The estimate must be admissible and consistent, as {@link Graph} describes, or the path
 * found may not be the cheapest.
 *
 * <p>The path leads from the vertex after the start to the target, in travel order; the start is
 * not part of it. With several starts and targets, the cheapest pair is used. If a start is a
 * target, the path is empty.
 *
 * <p>A search is set up with {@link #setupSearch}, run with {@link #search(long)} until it has
 * found a path or found that there is none, and can be dropped with {@link #abandonSearch()}. An
 * instance can be reused for any number of searches, but not by several threads at once.
 */
public class AStarPathFinder implements IncrementalPathFinder {

    /** How many vertices are expanded between two checks of the time limit. */
    private static final int ITERATIONS_PER_TIME_CHECK = 50;

    /** What the search knows about a vertex it has reached. */
    private static final class Node {
        /** Cost of the cheapest known path from a start. */
        long cost;
        /** Estimated remaining cost to the nearest target. */
        final long estimate;
        int parent;
        boolean hasParent;
        boolean closed;

        Node(long cost, long estimate) {
            this.cost = cost;
            this.estimate = estimate;
        }
    }

    private final OpenList openList = new OpenList();
    private final Map<Integer, Node> nodes = new HashMap<>();
    private final Set<Integer> targets = new HashSet<>();
    private final List<Integer> path = new ArrayList<>();
    private PathFinderStatus status = PathFinderStatus.SEARCH_NOT_STARTED;
    private Graph graph;

    /**
     * Returns the current status of the search.
     *
     * @return current pathfinder status
     */
    @Override
    public PathFinderStatus getStatus() {
        return status;
    }

    /**
     * Returns the path found by the most recent successful search.
     *
     * @return a copy of the path's vertices in travel order, without the start; empty if no path
     *         has been found or a start is a target
     */
    public List<Integer> retrievePath() {
        return List.copyOf(path);
    }

    /**
     * Finds the first step from a vertex toward the nearest of several targets with one complete
     * search.
     *
     * @param start the start vertex
     * @param targetVertices target vertices
     * @param graph the graph to search
     * @return the vertex after the start on the cheapest path, or empty if there is no path or
     *         the start is a target
     */
    public OptionalInt findFirstStep(int start, int[] targetVertices, Graph graph) {
        setupSearch(new int[]{start}, targetVertices, graph);
        if (search(-1) != PathFinderStatus.PATH_FOUND || path.isEmpty()) {
            return OptionalInt.empty();
        }
        return OptionalInt.of(path.getFirst());
    }

    /**
     * Continues the search until it finishes or the time limit is exceeded. A search that ran out
     * of time can be continued with another call. Once the search has finished, further calls do
     * not change its result.
     *
     * @param maxDuration maximum duration of this call in milliseconds, or a non-positive value
     *                    for no time limit
     * @return {@link PathFinderStatus#PATH_FOUND}, {@link PathFinderStatus#PATH_NOT_FOUND} if
     *         there is no path, or {@link PathFinderStatus#SEARCH_PAUSED} if the time limit was
     *         exceeded before the search finished
     * @throws IllegalStateException if no search has been set up
     * @throws IllegalArgumentException if the graph reports a negative edge cost
     */
    @Override
    public PathFinderStatus search(long maxDuration) {
        if (graph == null) {
            throw new IllegalStateException("No search has been set up.");
        }
        if (status == PathFinderStatus.PATH_FOUND || status == PathFinderStatus.PATH_NOT_FOUND) {
            return status;
        }

        long callStartTime = System.nanoTime();
        long maxNanos = TimeUnit.MILLISECONDS.toNanos(maxDuration);
        int iterations = 0;
        while (!openList.isEmpty()) {
            int vertex = openList.popSmallest();
            Node node = nodes.get(vertex);
            node.closed = true;

            if (targets.contains(vertex)) {
                buildPath(vertex);
                status = PathFinderStatus.PATH_FOUND;
                return status;
            }
            expand(vertex, node);

            iterations++;
            if (maxDuration > 0 && iterations % ITERATIONS_PER_TIME_CHECK == 0
                    && System.nanoTime() - callStartTime > maxNanos) {
                status = PathFinderStatus.SEARCH_PAUSED;
                return status;
            }
        }

        status = PathFinderStatus.PATH_NOT_FOUND;
        return status;
    }

    /**
     * Sets up a search from one or more vertices to the nearest of several targets. If a start is
     * already a target, the search is finished at once with an empty path.
     *
     * @param startVertices start vertices
     * @param targetVertices target vertices
     * @param graph the graph to search
     */
    public void setupSearch(int[] startVertices, int[] targetVertices, Graph graph) {
        abandonSearch();
        this.graph = graph;

        for (int target : targetVertices) {
            targets.add(target);
        }
        for (int start : startVertices) {
            if (targets.contains(start)) {
                status = PathFinderStatus.PATH_FOUND;
                return;
            }
            Node node = new Node(0, estimate(start));
            nodes.put(start, node);
            openList.add(start, node.estimate, node.estimate);
        }
    }

    /**
     * Resets all search state and discards any partial or completed path.
     */
    @Override
    public void abandonSearch() {
        openList.clear();
        nodes.clear();
        targets.clear();
        path.clear();
        graph = null;
        status = PathFinderStatus.SEARCH_NOT_STARTED;
    }

    /**
     * Relaxes the edges of a vertex whose cost is final.
     *
     * @param vertex the vertex
     * @param node what the search knows about it
     */
    private void expand(int vertex, Node node) {
        graph.forEachEdge(vertex, (successor, edgeCost) -> relax(vertex, node, successor, edgeCost));
    }

    /**
     * Records a cheaper path to a successor of an expanded vertex, if the edge gives one.
     *
     * @param vertex the expanded vertex
     * @param node what the search knows about it
     * @param successor the far end of the edge
     * @param edgeCost the edge's cost
     * @throws IllegalArgumentException if the edge cost is negative
     */
    private void relax(int vertex, Node node, int successor, int edgeCost) {
        if (edgeCost < 0) {
            throw new IllegalArgumentException("Negative edge cost " + edgeCost + " at vertex " + vertex);
        }
        long cost = node.cost + edgeCost;

        Node next = nodes.get(successor);
        if (next == null) {
            next = new Node(cost, estimate(successor));
            nodes.put(successor, next);
        } else if (next.closed || cost >= next.cost) {
            return;
        } else {
            next.cost = cost;
        }
        next.parent = vertex;
        next.hasParent = true;
        // Of equal scores, prefer the vertex estimated to be closest to a target.
        openList.add(successor, cost + next.estimate, next.estimate);
    }

    /**
     * Estimates the remaining cost from a vertex to the nearest target.
     *
     * @param vertex the vertex
     * @return the smallest of the graph's estimates to the targets, not negative
     */
    private long estimate(int vertex) {
        long best = Long.MAX_VALUE;
        for (int target : targets) {
            best = Math.clamp(graph.estimateCost(vertex, target), 0, best);
        }
        return targets.isEmpty() ? 0 : best;
    }

    /**
     * Builds the path to a reached target by following the parents back to a start.
     *
     * @param target the reached target
     */
    private void buildPath(int target) {
        path.clear();
        int vertex = target;
        Node node = nodes.get(target);
        while (node.hasParent) {
            path.add(vertex);
            vertex = node.parent;
            node = nodes.get(vertex);
        }
        Collections.reverse(path);
    }
}
