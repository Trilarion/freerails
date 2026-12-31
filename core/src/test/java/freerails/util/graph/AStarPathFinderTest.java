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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;


import java.util.OptionalInt;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Test for AStarPathFinder.
 */
public class AStarPathFinderTest {

    private TestMap map;
    private AStarPathFinder pathFinder;

    /**
     * Initializes the fixture before each test.
     * @throws Exception if the set up operation fails.
     */
    @BeforeEach
    protected void setUp() throws Exception {

        map = new TestMap();
        pathFinder = new AStarPathFinder();
    }

    /**
     * Tests findpath behavior.
     */
    @Test
    public void testFindpath() {
        OptionalInt i = pathFinder.findFirstStep(0, new int[]{1}, map);
        assertEquals(OptionalInt.of(1), i);

        i = pathFinder.findFirstStep(0, new int[]{5}, map);
        assertEquals(OptionalInt.of(1), i);

        i = pathFinder.findFirstStep(0, new int[]{4}, map);
        assertEquals(OptionalInt.of(1), i);

        i = pathFinder.findFirstStep(5, new int[]{7}, map);
        assertEquals(OptionalInt.of(6), i);

        i = pathFinder.findFirstStep(4, new int[]{1}, map);
        assertEquals(OptionalInt.of(2), i);

        i = pathFinder.findFirstStep(5, new int[]{0, 7}, map);
        assertEquals(OptionalInt.of(6), i);

        i = pathFinder.findFirstStep(5, new int[]{4}, map);
        assertEquals(OptionalInt.of(2), i);

        i = pathFinder.findFirstStep(4, new int[]{4}, map);
        assertEquals(OptionalInt.empty(), i);

        i = pathFinder.findFirstStep(2, new int[]{1}, map);
        assertEquals(OptionalInt.of(1), i);
    }

    /**
     * Provides test support for map.
     */
    private static class TestMap implements Graph {
        // Look at AStarPathFinderTest.svg to see it
        private final Node[] nodes = new Node[]{
                new Node(new int[]{1}, new int[]{11}), // 0
                new Node(new int[]{0, 5, 2}, new int[]{11, 4, 8}), // 1 //
                // try
                // {11,4,4}
                new Node(new int[]{5, 3, 4, 1}, new int[]{5, 10, 12, 8}), // 2
                // //try{5,10,12,4}
                new Node(new int[]{2}, new int[]{10}), // 3
                new Node(new int[]{5, 2}, new int[]{18, 12}), // 4
                new Node(new int[]{1, 6, 4, 2}, new int[]{4, 3, 18, 5}), // 5
                new Node(new int[]{5, 7}, new int[]{3, 4}), // 6
                new Node(new int[]{6}, new int[]{4}), // 7
        };

        /**
         * Reports the edges of a node.
         * @param vertex the node
         * @param consumer receives the edges
         */
        @Override
        public void forEachEdge(int vertex, EdgeConsumer consumer) {
            for (int i = 0; i < nodes[vertex].edges.length; i++) {
                consumer.accept(nodes[vertex].edges[i], nodes[vertex].distances[i]);
            }
        }
    }

    /**
     * Provides test support for node.
     */
    private static class Node {

        int[] edges;
        int[] distances;

        /**
         * Provides test support for node.
         */
        Node(int[] e, int[] d) {
            if (e.length != d.length) {
                throw new IllegalArgumentException("e.length=" + e.length  + ", e.length=" + e.length);
            }

            edges = e;
            distances = d;
        }
    }
}