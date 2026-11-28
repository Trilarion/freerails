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
 * Contract for a pathfinder whose search can be run in time-limited steps.
 */
public interface IncrementalPathFinder {

    /**
     * Returns the current state of the most recently configured search.
     *
     * @return current pathfinding status
     */
    PathFinderStatus getStatus();

    /**
     * Continues the search for at most the requested duration when the limit is positive; a
     * non-positive value lets the search run to completion. Once the search has finished, further
     * calls return the same result.
     *
     * @param maxDuration maximum duration of this call in milliseconds, or a non-positive value
     *                    for no time limit
     * @return {@link PathFinderStatus#PATH_FOUND}, {@link PathFinderStatus#PATH_NOT_FOUND}, or
     *         {@link PathFinderStatus#SEARCH_PAUSED} if the time limit was reached first
     * @throws IllegalStateException if no search has been set up
     */
    PathFinderStatus search(long maxDuration);

    /**
     * Clears the current search state and discards any partial or completed path.
     */
    void abandonSearch();
}
