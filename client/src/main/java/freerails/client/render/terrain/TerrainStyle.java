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

/**
 * The looks of the terrain between which a player can choose.
 */
public enum TerrainStyle {

    /** Soft natural colors with relief, woods, and waves. */
    NATURAL(Palette.NATURAL),
    /** An old survey map: pale colors, ink lines, and hachures. */
    VINTAGE(Palette.VINTAGE);

    private final Palette palette;

    /**
     * Creates a style.
     *
     * @param palette its colors
     */
    TerrainStyle(Palette palette) {
        this.palette = palette;
    }

    /**
     * Returns the colors.
     *
     * @return the palette
     */
    Palette palette() {
        return palette;
    }
}
