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


import java.util.NoSuchElementException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests {@link OpenList}.
 */
public class OpenListTest {

    private final OpenList openList = new OpenList();

    /**
     * Tests contains behavior.
     */
    @Test
    public void testContains() {
        assertFalse(openList.contains(0));
        openList.add(0, 4);
        assertTrue(openList.contains(0));
        assertFalse(openList.contains(4));
        openList.popSmallest();
        assertFalse(openList.contains(0));
    }

    /**
     * Tests that the smallest score is returned and removed first.
     */
    @Test
    public void testSmallestScore() {
        openList.add(0, 4);
        assertEquals(4, openList.smallestScore());
        openList.add(1, 5);
        assertEquals(4, openList.smallestScore());
        openList.add(5, 1);
        assertEquals(1, openList.smallestScore());
        assertEquals(5, openList.popSmallest());
        assertEquals(4, openList.smallestScore());
        assertEquals(0, openList.popSmallest());
        assertEquals(5, openList.smallestScore());
    }

    /**
     * Tests size and emptiness.
     */
    @Test
    public void testSize() {
        assertEquals(0, openList.size());
        assertTrue(openList.isEmpty());
        openList.add(0, 4);
        assertEquals(1, openList.size());
        assertFalse(openList.isEmpty());
        openList.popSmallest();
        assertEquals(0, openList.size());
        assertTrue(openList.isEmpty());
    }

    /**
     * Tests that adding a vertex again lowers or raises its score.
     */
    @Test
    public void testChangeScore() {
        openList.add(1, 4);
        openList.add(1, 6);
        assertEquals(1, openList.size());
        assertEquals(6, openList.smallestScore());
        assertEquals(6, openList.getScore(1));

        openList.add(2, 7);
        openList.add(2, 3);
        assertEquals(2, openList.popSmallest());
        openList.add(1, 9);
        openList.add(3, 8);
        assertEquals(3, openList.popSmallest());
        assertEquals(1, openList.popSmallest());
        assertTrue(openList.isEmpty());
    }

    /**
     * Tests that equal scores come out in the order they were added.
     */
    @Test
    public void testEqualScoresInOrderOfAdding() {
        openList.add(9, 2);
        openList.add(4, 2);
        assertEquals(9, openList.popSmallest());
        assertEquals(4, openList.popSmallest());
    }

    /**
     * Tests large scores and negative vertices.
     */
    @Test
    public void testLargeScores() {
        openList.add(-5, Long.MAX_VALUE);
        openList.add(Integer.MIN_VALUE, Long.MAX_VALUE - 1);
        assertEquals(Integer.MIN_VALUE, openList.popSmallest());
        assertEquals(-5, openList.popSmallest());
    }

    /**
     * Tests the empty open list.
     */
    @Test
    public void testEmpty() {
        TestUtils.assertThrows(NoSuchElementException.class, openList::popSmallest);
        TestUtils.assertThrows(NoSuchElementException.class, openList::smallestScore);
        TestUtils.assertThrows(NoSuchElementException.class, () -> openList.getScore(3));
        openList.add(3, 1);
        openList.clear();
        assertTrue(openList.isEmpty());
        TestUtils.assertThrows(NoSuchElementException.class, openList::popSmallest);
    }

    /**
     * Tests that a smaller tie-breaker comes first among equal scores.
     */
    @Test
    public void testTieBreaker() {
        openList.add(1, 5, 9);
        openList.add(2, 5, 3);
        openList.add(3, 4, 99);
        assertEquals(3, openList.popSmallest());
        assertEquals(2, openList.popSmallest());
        assertEquals(1, openList.popSmallest());
    }
}
