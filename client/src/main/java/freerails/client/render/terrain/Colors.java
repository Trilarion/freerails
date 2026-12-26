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

package freerails.client.render.terrain;

import java.awt.Color;

/**
 * Calculates with colors given as {@code 0xRRGGBB}.
 */
final class Colors {

    /** Hidden: only static methods. */
    private Colors() {}

    /**
     * Mixes two colors.
     *
     * @param first the color at 0
     * @param second the color at 1
     * @param share the share of the second color; outside 0 to 1 it counts as the nearer limit
     * @return the mixed color
     */
    static int mix(int first, int second, double share) {
        int q = share <= 0 ? 0 : share >= 1 ? 256 : (int) (share * 256 + 0.5);
        if (q == 0) {
            return first & 0xffffff;
        }
        if (q == 256) {
            return second & 0xffffff;
        }
        int p = 256 - q;
        // red and blue together, then green
        return ((((first & 0xff00ff) * p + (second & 0xff00ff) * q + 0x800080) >>> 8) & 0xff00ff)
                | ((((first & 0xff00) * p + (second & 0xff00) * q + 0x8000) >>> 8) & 0xff00);
    }

    /**
     * Makes a color brighter or darker.
     *
     * @param color the color
     * @param factor the factor of each component, which stay within their range
     * @return the changed color
     */
    static int scale(int color, double factor) {
        int q = Math.max(0, (int) (factor * 256 + 0.5));
        int red = (color >> 16 & 255) * q >> 8;
        int green = (color >> 8 & 255) * q >> 8;
        int blue = (color & 255) * q >> 8;
        return Math.min(255, red) << 16 | Math.min(255, green) << 8 | Math.min(255, blue);
    }

    /**
     * Returns a color for drawing.
     *
     * @param color the color
     * @param opacity how much it covers, from 0 to 1
     * @return the color
     */
    static Color of(int color, double opacity) {
        return new Color(color >> 16 & 255, color >> 8 & 255, color & 255, (int) (opacity * 255));
    }
}
