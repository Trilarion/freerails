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

package freerails.model.operations;

import freerails.model.map.MapConstants;
import freerails.model.player.Player;
import freerails.model.train.Train;
import freerails.model.train.motion.TrainPositionOnMap;
import freerails.model.world.UnmodifiableWorld;
import freerails.util.geometry.IntPoint2D;

import java.util.OptionalInt;

/** Finds a player's train at a map location. */
public final class TrainLookup {

    /** How far a train may be from the center of a tile, so that it is on or next to the tile. */
    private static final double MAX_DISTANCE = 1.5 * MapConstants.MODEL_UNITS_PER_TILE;

    /** Prevents instantiation of this utility class. */
    private TrainLookup() {
    }

    /**
     * Finds the player's train whose engine or wagons are on or next to a tile now. Of several
     * trains it is the nearest one.
     *
     * @param world world containing trains
     * @param player owner whose trains are searched
     * @param location the tile
     * @return the train identifier, or empty if no train is there
     */
    public static OptionalInt nearestTrain(UnmodifiableWorld world, Player player, IntPoint2D location) {
        double x = (location.x() + 0.5) * MapConstants.MODEL_UNITS_PER_TILE;
        double y = (location.y() + 0.5) * MapConstants.MODEL_UNITS_PER_TILE;
        int time = world.getClock().getCurrentTime().ticks();
        OptionalInt nearest = OptionalInt.empty();
        double nearestDistance = MAX_DISTANCE;
        for (Train train : world.getTrains(player)) {
            double distance = distance(train.positionAt(time), x, y);
            if (distance < nearestDistance) {
                nearestDistance = distance;
                nearest = OptionalInt.of(train.getId());
            }
        }
        return nearest;
    }

    /** Returns the distance of a point from the line that a train covers. */
    private static double distance(TrainPositionOnMap position, double x, double y) {
        IntPoint2D previous = position.getP(0);
        double distance = Math.hypot(previous.x() - x, previous.y() - y);
        for (int i = 1; i < position.getLength(); i++) {
            IntPoint2D next = position.getP(i);
            distance = Math.min(distance, distance(previous, next, x, y));
            previous = next;
        }
        return distance;
    }

    /** Returns the distance of a point from the line between two points. */
    private static double distance(IntPoint2D from, IntPoint2D to, double x, double y) {
        double dx = to.x() - from.x();
        double dy = to.y() - from.y();
        double squaredLength = dx * dx + dy * dy;
        double along = squaredLength == 0 ? 0
                : Math.clamp(((x - from.x()) * dx + (y - from.y()) * dy) / squaredLength, 0.0, 1.0);
        return Math.hypot(from.x() + along * dx - x, from.y() + along * dy - y);
    }
}
