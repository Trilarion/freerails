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

import freerails.model.map.PositionOnTrack;
import freerails.model.map.TileTransition;
import freerails.model.world.UnmodifiableWorld;
import freerails.util.geometry.IntPoint2D;
import freerails.util.graph.PathFinderStatus;
import freerails.util.graph.PathNotFoundException;
import freerails.model.track.NoTrackException;

/**
 * Finds the way for trains along existing track.
 */
public final class TrackRouting {

    /** Prevents instantiation of this utility class. */
    private TrackRouting() {
    }

    /**
     * Finds the first direction of a path from the current position to a
     * target. If no path exists, it selects an available adjacent track edge.
     *
     * @param world world containing track
     * @param currentPosition current encoded position on track
     * @param target destination tile
     * @return transition to follow from the current position
     * @throws NoTrackException if the current position has no usable track
     */
    public static TileTransition findNextStep(UnmodifiableWorld world, PositionOnTrack currentPosition, IntPoint2D target) {
        PathOnTrackFinder pathFinder = new PathOnTrackFinder(world);
        try {
            pathFinder.setupSearch(currentPosition.getLocation(), target);
            if (pathFinder.search(-1) == PathFinderStatus.PATH_FOUND) {
                TileTransition[] pathAsVectors = pathFinder.pathAsVectors();
                if (pathAsVectors.length > 0) {
                    return pathAsVectors[0];
                }
            }
        } catch (PathNotFoundException e) {
            // There is no track at one of the points; fall through to any legal direction.
        }
        // No path, or already at the target: go in any legal direction.
        return FlatTrackExplorer.firstStep(world, currentPosition).getComingFrom();
    }
}
