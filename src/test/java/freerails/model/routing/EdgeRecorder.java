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

/**
 * Records the edges that a track explorer reports, in order, so tests can compare them.
 */
public final class EdgeRecorder {

    /**
     * Prevents instantiation of this helper class.
     */
    private EdgeRecorder() {
    }

    /**
     * Lists the edges of positions as {@code "from -> to : cost"} lines, in the explorer's order.
     *
     * @param explorer the explorer
     * @param positions encoded positions whose edges are listed
     * @return one line per edge
     */
    public static List<String> edges(Graph explorer, Iterable<Integer> positions) {
        List<String> lines = new ArrayList<>();
        for (int position : positions) {
            explorer.forEachEdge(position, (to, cost) -> lines.add(position + " -> " + to + " : " + cost));
        }
        return lines;
    }

    /**
     * Returns a fingerprint of an edge list.
     *
     * @param lines the edge lines
     * @return the number of lines and a hash of their text
     */
    public static String fingerprint(List<String> lines) {
        return lines.size() + "/" + String.join("\n", lines).hashCode();
    }
}
