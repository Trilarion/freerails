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

/*
 * MapView.java
 *
 */
package freerails.client.renderer.map;

import freerails.util.geometry.IntPoint2D;

import java.awt.*;

/**
 * Paints a layer of the map which might be buffered.
 */
public interface MapLayerRenderer {

    /**
     * Performs the paint tile operation.
     *
     * @param g the graphics context used for drawing
     * @param tileLocation the map coordinate
     */
    void paintTile(Graphics g, IntPoint2D tileLocation);

    /**
     * Performs the refresh tile operation.
     *
     * @param tileLocation the map coordinate
     */
    void refreshTile(IntPoint2D tileLocation);

    /**
     * Performs the refresh all operation.
     */
    void refreshAll();

    /**
     * Performs the paint rect operation.
     *
     * @param g the graphics context used for drawing
     * @param visibleRect the visible area to render
     */
    void paintRect(Graphics g, Rectangle visibleRect);
}