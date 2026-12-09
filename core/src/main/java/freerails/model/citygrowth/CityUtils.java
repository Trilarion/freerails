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

package freerails.model.citygrowth;

import freerails.model.world.UnmodifiableWorld;
import freerails.util.geometry.IntPoint2D;
import freerails.model.city.City;
import org.jetbrains.annotations.NotNull;

import java.util.NoSuchElementException;

/** Utility methods for city-related lookups. */
public final class CityUtils {

    /** Prevents instantiation of this utility class. */
    private CityUtils() {
    }

    /**
     * Finds the nearest city and returns that name, so that a station can be
     * named appropriately.
     *
     * @param world world containing candidate cities
     * @param location coordinate from which distance is measured
     * @return the name of the closest city
     * @throws NoSuchElementException if the world contains no cities
     */
    public static String findNearestCity(@NotNull UnmodifiableWorld world, @NotNull IntPoint2D location) {
        double closestDistance = Double.MAX_VALUE;
        String cityName = null;

        for (City city: world.getCities()) {
            IntPoint2D delta = IntPoint2D.subtract(location, city.getLocation());
            double distance = delta.norm();
            if (distance < closestDistance) {
                closestDistance = distance;
                cityName = city.getName();
            }
        }

        if (cityName != null) {
            return cityName;
        } else {
            throw new NoSuchElementException();
        }
    }
}
