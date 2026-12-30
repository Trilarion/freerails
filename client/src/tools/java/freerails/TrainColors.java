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

package freerails;

import java.awt.Color;

/**
 * The colors of the engines and wagons, shared by their overhead and side views. The color of a
 * wagon shows its cargo.
 */
final class TrainColors {

    static final Color OUTLINE = new Color(0x1c1a1a);
    static final Color METAL = new Color(0x3a3a3e);
    static final Color BRASS = new Color(0xe0b040);
    static final Color BUFFER_BEAM = new Color(0xc02818);

    static final Color GRASSHOPPER = new Color(0x1f8a2a);
    static final Color NORRIS = new Color(0x55585f);

    static final Color COFFEE = new Color(0xb01010);
    static final Color FOOD = new Color(0xf7e02c);
    static final Color SUGAR = new Color(0x5c5858);
    static final Color GRAIN_WAGON = new Color(0xc8606a);
    static final Color GRAIN = new Color(0xf0c8a8);
    static final Color LIVESTOCK = new Color(0xd8cc30);
    static final Color MAIL = new Color(0xe01818);
    static final Color PASSENGERS = new Color(0x2030c8);
    static final Color COACH_ROOF = new Color(0xe8e8ea);
    static final Color OIL = new Color(0x55565c);
    static final Color PETROLEUM = new Color(0xd98a8a);
    static final Color EXPORT_GOODS = new Color(0xb01010);
    static final Color MFG_GOODS = new Color(0xf7e02c);
    static final Color WOOD = new Color(0xeea24c);
    static final Color WOOD_STRAP = new Color(0x2c2018);
    static final Color CRATE = new Color(0x8a6a2c);

    private TrainColors() {
    }

    /**
     * Mixes a color with white or black.
     *
     * @param color the color
     * @param amount the part of white if positive, up to 1, or of black if negative
     * @return the mixed color
     */
    static Color shade(Color color, double amount) {
        int target = amount > 0 ? 255 : 0;
        double part = Math.min(1, Math.abs(amount));
        return new Color(mix(color.getRed(), target, part), mix(color.getGreen(), target, part),
                mix(color.getBlue(), target, part));
    }

    /** Returns a value between two others, at a part of the way from the first to the second. */
    private static int mix(int from, int to, double part) {
        return (int) Math.round(from + (to - from) * part);
    }
}
