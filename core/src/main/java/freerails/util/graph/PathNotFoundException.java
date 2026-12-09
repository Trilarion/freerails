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

import java.io.Serial;

/**
 * Thrown when a path search cannot be set up, for example because a start or target does not
 * exist in the graph.
 */
public class PathNotFoundException extends Exception {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * @param message message
     * @param cause   cause
     */
    public PathNotFoundException(String message, Throwable cause) {
        super(message, cause);
    }

    /**
     * Creates an exception wrapping the underlying failure.
     *
     * @param cause underlying cause
     */
    public PathNotFoundException(Throwable cause) {
        super(cause);
    }

    /**
     * Creates an exception with a detail message.
     *
     * @param message explanation of why the path could not be found
     */
    public PathNotFoundException(String message) {
        super(message);
    }
}