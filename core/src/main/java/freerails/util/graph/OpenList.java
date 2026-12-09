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

import java.util.HashMap;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.PriorityQueue;

/**
 * The frontier of a path search: vertices with a score, of which the one with the smallest score
 * is taken next.
 *
 * <p>Changing the score of a vertex adds a new queue entry instead of removing the old one, which
 * a {@link PriorityQueue} can only do in linear time. Outdated entries are skipped when they
 * reach the head of the queue, so every operation takes logarithmic time.
 */
final class OpenList {

    /**
     * A queue entry, ordered by score, then by tie-breaker, then by the order of adding.
     *
     * @param score the vertex's score when the entry was added
     * @param tieBreaker orders entries of equal score; smaller first
     * @param sequence order in which entries were added
     * @param vertex the vertex
     */
    private record Entry(long score, long tieBreaker, long sequence, int vertex) implements Comparable<Entry> {
        @Override
        public int compareTo(Entry other) {
            int byScore = Long.compare(score, other.score);
            if (byScore != 0) {
                return byScore;
            }
            int byTieBreaker = Long.compare(tieBreaker, other.tieBreaker);
            return byTieBreaker != 0 ? byTieBreaker : Long.compare(sequence, other.sequence);
        }
    }

    private final PriorityQueue<Entry> queue = new PriorityQueue<>();
    /** The current score of every vertex in the frontier. */
    private final Map<Integer, Long> scores = new HashMap<>();
    private long nextSequence;

    /**
     * Removes all vertices.
     */
    void clear() {
        queue.clear();
        scores.clear();
        nextSequence = 0;
    }

    /**
     * Adds a vertex, or changes its score if it is already in the frontier.
     *
     * @param vertex the vertex
     * @param score its score
     */
    void add(int vertex, long score) {
        add(vertex, score, 0);
    }

    /**
     * Adds a vertex, or changes its score if it is already in the frontier. Of vertices with
     * equal scores, the one with the smaller tie-breaker is taken first.
     *
     * @param vertex the vertex
     * @param score its score
     * @param tieBreaker orders it among vertices of equal score
     */
    void add(int vertex, long score, long tieBreaker) {
        scores.put(vertex, score);
        queue.add(new Entry(score, tieBreaker, nextSequence++, vertex));
    }

    /**
     * Tests whether a vertex is in the frontier.
     *
     * @param vertex the vertex
     * @return {@code true} if it is
     */
    boolean contains(int vertex) {
        return scores.containsKey(vertex);
    }

    /**
     * Returns the score of a vertex in the frontier.
     *
     * @param vertex the vertex
     * @return its score
     * @throws NoSuchElementException if the vertex is not in the frontier
     */
    long getScore(int vertex) {
        Long score = scores.get(vertex);
        if (score == null) {
            throw new NoSuchElementException("Vertex is not in the open list: " + vertex);
        }
        return score;
    }

    /**
     * Returns the smallest score in the frontier.
     *
     * @return the smallest score
     * @throws NoSuchElementException if the frontier is empty
     */
    long smallestScore() {
        return head().score();
    }

    /**
     * Removes the vertex with the smallest score; of equal scores, the one with the smallest
     * tie-breaker, and of those, the one added first.
     *
     * @return the vertex
     * @throws NoSuchElementException if the frontier is empty
     */
    int popSmallest() {
        Entry entry = head();
        queue.remove();
        scores.remove(entry.vertex());
        return entry.vertex();
    }

    /**
     * Tests whether the frontier is empty.
     *
     * @return {@code true} if it has no vertices
     */
    boolean isEmpty() {
        return scores.isEmpty();
    }

    /**
     * Returns the number of vertices in the frontier.
     *
     * @return the number of vertices
     */
    int size() {
        return scores.size();
    }

    /**
     * Drops outdated entries from the head of the queue and returns the current head.
     *
     * @return the entry with the smallest score
     * @throws NoSuchElementException if the frontier is empty
     */
    private Entry head() {
        while (true) {
            Entry entry = queue.element();
            Long score = scores.get(entry.vertex());
            if (score != null && score == entry.score()) {
                return entry;
            }
            queue.remove();
        }
    }
}
