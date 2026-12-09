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
 * Lifecycle status of an incremental path search.
 */
public enum PathFinderStatus {

    /** No search has been set up, or it has been abandoned. */
    SEARCH_NOT_STARTED,
    /** The search ran out of time and can be continued. */
    SEARCH_PAUSED,
    /** The search has finished and found a path. */
    PATH_FOUND,
    /** The search has finished and there is no path. */
    PATH_NOT_FOUND
}
