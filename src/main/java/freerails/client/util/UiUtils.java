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

package freerails.client.util;

/**
 * Utility conversions used by desktop views.
 */
public final class UiUtils {

    /**
     * Prevents instantiation of this utility class.
     */
    private UiUtils() {}

    /**
     * Converts a hexadecimal RGB string to the packed ARGB format used by
     * buffered map images.
     *
     * @param colorString hexadecimal RGB text, without a prefix
     * @return packed ARGB color value
     * @throws NumberFormatException if the string is not a valid hexadecimal integer
     */
    public static int stringToRGBValue(String colorString) {
        int rgb = Integer.parseInt(colorString, 16);

        /*
         * We need to change the format of the rgb value to the same one as used
         * by the the BufferedImage that stores the map.
         */
        rgb = new java.awt.Color(rgb).getRGB();

        return rgb;
    }
}
