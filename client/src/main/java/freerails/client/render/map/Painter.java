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

import freerails.client.render.asset.ZoomLevel;
import java.awt.*;

/**
 * Paints a layer of the map view that changes from frame to frame.
 */
public interface Painter {

    /**
     * Paints this layer within the currently visible rectangle.
     *
     * @param g graphics context to draw with
     * @param newVisibleRectangle visible area to repaint
     * @param overlay what to draw on top of the world in this frame
     * @param zoom the zoom level
     */
    void paint(Graphics2D g, Rectangle newVisibleRectangle, MapOverlay overlay, ZoomLevel zoom);
}
