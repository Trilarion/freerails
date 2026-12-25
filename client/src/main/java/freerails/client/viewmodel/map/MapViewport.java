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
     * @return the visible area, at least one pixel wide and high and not larger than the map
     */
    public IntRectangle visibleArea(IntPoint2D mapPixels) {
        int areaWidth = Math.clamp((int) Math.ceil(width), 1, Math.max(1, mapPixels.x()));
        int areaHeight = Math.clamp((int) Math.ceil(height), 1, Math.max(1, mapPixels.y()));
        long x = Math.round(horizontalValue * scrollRange(mapPixels.x(), width));
        long y = Math.round(verticalValue * scrollRange(mapPixels.y(), height));
        return new IntRectangle(
                Math.clamp(x, 0, Math.max(0, mapPixels.x() - areaWidth)),
                Math.clamp(y, 0, Math.max(0, mapPixels.y() - areaHeight)),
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
     * Returns this viewport after the size of the map changed, with a point of the map at the same
     * place of the viewport, as far as the map's edges allow. A map that is smaller than the
     * viewport is centered in it.
     *
     * @param mapX the horizontal position of the point in pixels of the old map
     * @param mapY the vertical position of the point in pixels of the old map
     * @param oldPixels the size of the old map in pixels
     * @param newPixels the size of the new map in pixels
     * @return the scrolled viewport
     */
    public MapViewport zoomedAround(double mapX, double mapY, IntPoint2D oldPixels, IntPoint2D newPixels) {
        return new MapViewport(width, height,
                zoomedPosition(mapX, horizontalValue, width, oldPixels.x(), newPixels.x()),
                zoomedPosition(mapY, verticalValue, height, oldPixels.y(), newPixels.y()));
    }

    /**
     * Returns the scroll position in one direction that keeps a point in place.
     *
     * @param point the position of the point on the old map in pixels
     * @param value the old scroll position
     * @param viewportLength the length of the viewport in pixels
     * @param oldLength the length of the old map in pixels
     * @param newLength the length of the new map in pixels
     * @return the new scroll position from 0 to 1
     */
    private static double zoomedPosition(double point, double value, double viewportLength, int oldLength,
                                         int newLength) {
        double oldRange = scrollRange(oldLength, viewportLength);
        // A map that fits does not scroll, but has a margin on each side.
        double margin = Math.max(0, (viewportLength - oldLength) / 2);
        double onMap = Math.clamp(point, 0, oldLength);
        double inViewport = onMap - value * oldRange + margin;
        return position(onMap * newLength / oldLength - inViewport, scrollRange(newLength, viewportLength));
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
