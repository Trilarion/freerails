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

import freerails.util.TestUtils;
import org.junit.jupiter.api.Test;


import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests the results of {@link AStarPathFinder} on small and random graphs, against a
 * reference Dijkstra.
 */
public class PathFinderBehaviorTest {

    private final AStarPathFinder pathFinder = new AStarPathFinder();

    /**
     * Runs a complete search and returns its path.
     *
     * @param graph the graph
     * @param starts start vertices
     * @param targets target vertices
     * @return the path, without the start, or {@code null} if there is no path
     */
    private List<Integer> findPath(TestGraph graph, int[] starts, int[] targets) {
        pathFinder.setupSearch(starts, targets, graph);
        PathFinderStatus status = pathFinder.search(-1);
        assertEquals(status, pathFinder.getStatus());
        return status == PathFinderStatus.PATH_FOUND ? pathFinder.retrievePath() : null;
    }

    /** The cheapest path wins even if it has more steps. */
    @Test
    public void testPrefersCheaperPathWithMoreSteps() {
        TestGraph graph = new TestGraph().twoWay(0, 1, 10).twoWay(0, 2, 1).twoWay(2, 3, 1).twoWay(3, 1, 1);
        assertEquals(List.of(2, 3, 1), findPath(graph, new int[]{0}, new int[]{1}));
        assertEquals(PathFinderStatus.PATH_FOUND, pathFinder.getStatus());
    }

    /** An unreachable target is reported as not found. */
    @Test
    public void testUnreachableTarget() {
        TestGraph graph = new TestGraph().twoWay(0, 1, 1).twoWay(2, 3, 1);
        assertNull(findPath(graph, new int[]{0}, new int[]{3}));
        assertEquals(PathFinderStatus.PATH_NOT_FOUND, pathFinder.getStatus());
        assertEquals(List.of(), pathFinder.retrievePath());
    }

    /** With several starts and targets, the cheapest pair is used. */
    @Test
    public void testCheapestOfSeveralStartsAndTargets() {
        TestGraph graph = new TestGraph().twoWay(0, 1, 5).twoWay(1, 2, 5).twoWay(3, 4, 1).twoWay(4, 5, 1);
        int[] starts = {0, 3};
        int[] targets = {2, 5};
        List<Integer> path = findPath(graph, starts, targets);
        assertEquals(List.of(4, 5), path);
        assertEquals(2, graph.pathCost(starts, path));
    }

    /** A paused and resumed search finds a path as cheap as one unlimited search. */
    @Test
    public void testResumedSearchMatchesUnlimitedSearch() {
        TestGraph graph = TestGraph.grid(150);
        int[] starts = {0};
        int[] targets = {150 * 150 - 1};
        long unlimited = graph.pathCost(starts, findPath(graph, starts, targets));

        pathFinder.setupSearch(starts, targets, graph);
        PathFinderStatus status = pathFinder.search(1);
        while (status == PathFinderStatus.SEARCH_PAUSED) {
            assertEquals(PathFinderStatus.SEARCH_PAUSED, pathFinder.getStatus());
            status = pathFinder.search(1);
        }
        assertEquals(PathFinderStatus.PATH_FOUND, status);
        assertEquals(unlimited, graph.pathCost(starts, pathFinder.retrievePath()));
    }

    /** One path finder can be reused for another search after abandoning one. */
    @Test
    public void testReuseAfterAbandon() {
        TestGraph graph = new TestGraph().twoWay(0, 1, 1).twoWay(1, 2, 1).twoWay(2, 3, 1);
        assertEquals(List.of(1, 2, 3), findPath(graph, new int[]{0}, new int[]{3}));
        pathFinder.abandonSearch();
        assertEquals(PathFinderStatus.SEARCH_NOT_STARTED, pathFinder.getStatus());
        assertEquals(List.of(2, 1), findPath(graph, new int[]{3}, new int[]{1}));
    }

    /** On random symmetric graphs, found paths are valid and as cheap as the reference. */
    @Test
    public void testMatchesReferenceOnRandomGraphs() {
        Random random = new Random(42);
        for (int i = 0; i < 200; i++) {
            int vertices = 2 + random.nextInt(30);
            TestGraph graph = TestGraph.randomSymmetric(random, vertices, random.nextInt(3 * vertices), 20);
            int[] starts = {random.nextInt(vertices)};
            int[] targets = {random.nextInt(vertices)};
            if (starts[0] == targets[0]) {
                continue;
            }
            long expected = graph.shortestCost(starts, targets);
            List<Integer> path = findPath(graph, starts, targets);
            assertEquals(expected, path == null ? -1 : graph.pathCost(starts, path), "graph " + i);
        }
    }

    /** C2: searching again after a path is found must not change the path. */
    @Test
    public void testSearchAfterFoundKeepsPath() {
        TestGraph graph = new TestGraph().twoWay(0, 1, 1).twoWay(1, 2, 1).twoWay(0, 3, 5);
        List<Integer> path = findPath(graph, new int[]{0}, new int[]{2});
        assertEquals(PathFinderStatus.PATH_FOUND, pathFinder.search(-1));
        assertEquals(path, pathFinder.retrievePath());
    }

    /** C3: zero-cost edges in both directions must not loop forever. */
    @Test
    public void testZeroCostCycleTerminates() {
        TestGraph graph = new TestGraph().twoWay(0, 1, 0).twoWay(1, 2, 0).twoWay(2, 3, 1).twoWay(0, 2, 0);
        assertEquals(1, graph.pathCost(new int[]{0}, findPath(graph, new int[]{0}, new int[]{3})));
    }

    /** C4: large costs and vertex numbers must not overflow. */
    @Test
    public void testLargeCostsAndVertices() {
        int big = Integer.MAX_VALUE - 1;
        // The path through big costs twice Integer.MAX_VALUE, which overflows an int sum.
        TestGraph graph = new TestGraph().twoWay(-big, big, Integer.MAX_VALUE)
                .twoWay(big, 7, Integer.MAX_VALUE).twoWay(-big, 7, Integer.MAX_VALUE);
        assertEquals(List.of(7), findPath(graph, new int[]{-big}, new int[]{7}));
    }

    /** A negative edge cost is rejected. */
    @Test
    public void testNegativeEdgeCost() {
        TestGraph graph = new TestGraph().twoWay(0, 1, -1);
        pathFinder.setupSearch(new int[]{0}, new int[]{1}, graph);
        TestUtils.assertThrows(IllegalArgumentException.class, () -> pathFinder.search(-1));
    }

    /** C7: a start that is a target is a found path without steps. */
    @Test
    public void testStartIsTarget() {
        TestGraph graph = new TestGraph().twoWay(0, 1, 1);
        assertEquals(List.of(), findPath(graph, new int[]{0}, new int[]{0}));
        assertEquals(PathFinderStatus.PATH_FOUND, pathFinder.getStatus());
    }

    /** C8: searching without setting up a search is a usage error. */
    @Test
    public void testSearchWithoutSetup() {
        TestUtils.assertThrows(IllegalStateException.class, () -> pathFinder.search(-1));
    }

    /** C1: on a one-way graph the path follows the edges' direction. */
    @Test
    public void testOneWayGraph() {
        TestGraph graph = new TestGraph().oneWay(0, 1, 1).oneWay(1, 2, 1).oneWay(2, 0, 1);
        assertEquals(List.of(1, 2), findPath(graph, new int[]{0}, new int[]{2}));
    }

    /** With a consistent estimate, found paths are as cheap as the reference on random grids. */
    @Test
    public void testEstimateKeepsPathsCheapest() {
        Random random = new Random(7);
        for (int i = 0; i < 50; i++) {
            int size = 2 + random.nextInt(15);
            TestGraph graph = TestGraph.gridWithEstimate(random, size, 9);
            int[] starts = {random.nextInt(size * size)};
            int[] targets = {random.nextInt(size * size), random.nextInt(size * size)};
            if (starts[0] == targets[0] || starts[0] == targets[1]) {
                continue;
            }
            assertEquals(graph.shortestCost(starts, targets),
                    graph.pathCost(starts, findPath(graph, starts, targets)), "grid " + i);
        }
    }

    /** The estimate lets the search explore fewer edges than without it. */
    @Test
    public void testEstimateExploresFewerEdges() {
        TestGraph withEstimate = TestGraph.gridWithEstimate(new Random(3), 60, 1);
        TestGraph withoutEstimate = TestGraph.gridWithEstimate(new Random(3), 60, 1).withoutEstimate();
        int[] starts = {0};
        int[] targets = {60 * 30 + 59};
        long cost = withEstimate.pathCost(starts, findPath(withEstimate, starts, targets));
        assertEquals(cost, withoutEstimate.pathCost(starts, findPath(withoutEstimate, starts, targets)));
        assertTrue(withEstimate.exploredEdges() * 2 < withoutEstimate.exploredEdges(),
                withEstimate.exploredEdges() + " < " + withoutEstimate.exploredEdges());
    }
}
