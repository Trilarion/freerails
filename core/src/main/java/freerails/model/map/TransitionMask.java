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

package freerails.model.map;

import java.io.Serializable;

/**
 * An 8-bit mask of the directions a tile is left by, clockwise from north. Implemented by a single
 * {@link TileTransition} and by the track configurations built from several transitions.
 */
public interface TransitionMask extends Serializable {

    /**
     * Returns the directional bit mask, clockwise from north.
     *
     * @return the 8-bit directional mask
     */
    int get8bitTemplate();
}