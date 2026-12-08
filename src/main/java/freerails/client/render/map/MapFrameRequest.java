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

package freerails.client.render.map;

import freerails.util.geometry.IntPoint2D;

import java.util.Objects;

/**
 * What a frame of the map shows: the visible part of the map and the state of the user interface
 * that is drawn on top of the world. The user interface thread takes it, the renderer uses it on
 * its own thread.
 *
 * @param viewportWidth the width of the visible part, in pixels
 * @param viewportHeight the height of the visible part, in pixels
 * @param horizontalValue the horizontal scroll position, from 0 to 1
 * @param verticalValue the vertical scroll position, from 0 to 1
 * @param cursor the tile of the map cursor
 * @param cursorMessage the message at the cursor, or {@code null}
 * @param showCargoAtStations whether the cargo waiting at stations is drawn
 * @param showStationBorders whether the area stations serve is drawn
 */
public record MapFrameRequest(double viewportWidth, double viewportHeight, double horizontalValue,
                              double verticalValue, IntPoint2D cursor, String cursorMessage,
                              boolean showCargoAtStations, boolean showStationBorders) {

    /**
     * Checks the values.
     *
     * @throws NullPointerException if the cursor is null
     */
    public MapFrameRequest {
        Objects.requireNonNull(cursor, "cursor");
    }
}
