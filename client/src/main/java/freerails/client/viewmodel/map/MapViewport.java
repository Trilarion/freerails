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

package freerails.client.viewmodel.map;

import freerails.util.geometry.IntPoint2D;
import freerails.util.geometry.IntRectangle;

/**
 * The visible part of the detailed map, as the view scrolls it, and the arithmetic of scrolling.
 *
 * @param width the width of the viewport in pixels
 * @param height the height of the viewport in pixels
 * @param horizontalValue the horizontal scroll position, from 0 to 1
 * @param verticalValue the vertical scroll position, from 0 to 1
 */
public record MapViewport(double width, double height, double horizontalValue, double verticalValue) {

    /**
     * Returns the pixels of the map that are visible.
     *
     * @param mapPixels the size of the map in pixels
     * @return the visible area, at least one pixel wide and high
     */
    public IntRectangle visibleArea(IntPoint2D mapPixels) {
        int areaWidth = Math.max(1, (int) Math.ceil(width));
        int areaHeight = Math.max(1, (int) Math.ceil(height));
        long x = Math.round(horizontalValue * scrollRange(mapPixels.x(), width));
        long y = Math.round(verticalValue * scrollRange(mapPixels.y(), height));
        return new IntRectangle(
                (int) Math.clamp(x, 0, Math.max(0, mapPixels.x() - areaWidth)),
                (int) Math.clamp(y, 0, Math.max(0, mapPixels.y() - areaHeight)),
                areaWidth, areaHeight);
    }

    /**
     * Returns this viewport scrolled so that a point of the map is in its middle, as far as the
     * map's edges allow.
     *
     * @param mapX the horizontal position of the point in map pixels
     * @param mapY the vertical position of the point in map pixels
     * @param mapPixels the size of the map in pixels
     * @return the scrolled viewport
     */
    public MapViewport centeredOn(double mapX, double mapY, IntPoint2D mapPixels) {
        return new MapViewport(width, height,
                position(mapX - width / 2, scrollRange(mapPixels.x(), width)),
                position(mapY - height / 2, scrollRange(mapPixels.y(), height)));
    }

    /**
     * Returns this viewport after the map was dragged, as far as the map's edges allow.
     *
     * @param deltaX how far the map was dragged to the right, in pixels
     * @param deltaY how far the map was dragged down, in pixels
     * @param mapPixels the size of the map in pixels
     * @return the scrolled viewport
     */
    public MapViewport draggedBy(double deltaX, double deltaY, IntPoint2D mapPixels) {
        double rangeX = scrollRange(mapPixels.x(), width);
        double rangeY = scrollRange(mapPixels.y(), height);
        return new MapViewport(width, height,
                position(horizontalValue * rangeX - deltaX, rangeX),
                position(verticalValue * rangeY - deltaY, rangeY));
    }

    /**
     * Returns how far the map can scroll in one direction.
     *
     * @param mapLength the length of the map in pixels
     * @param viewportLength the length of the viewport in pixels
     * @return the scrollable pixels, zero if the map fits
     */
    private static double scrollRange(int mapLength, double viewportLength) {
        return Math.max(0, mapLength - viewportLength);
    }

    /**
     * Returns the scroll position of an offset.
     *
     * @param offset the pixels scrolled
     * @param range the scrollable pixels
     * @return the position from 0 to 1
     */
    private static double position(double offset, double range) {
        return range == 0 ? 0 : Math.clamp(offset / range, 0, 1);
    }
}
