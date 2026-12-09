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

package freerails.util.geometry;

import java.io.Serial;
import java.io.Serializable;

/**
 * Immutable axis-aligned rectangle on an integer grid. It covers the cells with
 * {@code x <= cellX < x + width} and {@code y <= cellY < y + height}; a rectangle whose width or
 * height is zero or negative covers no cells.
 *
 * @param x the leftmost column
 * @param y the topmost row
 * @param width the number of columns
 * @param height the number of rows
 */
public record IntRectangle(int x, int y, int width, int height) implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Returns whether this rectangle covers no cells.
     *
     * @return {@code true} if the width or height is zero or negative
     */
    public boolean isEmpty() {
        return width <= 0 || height <= 0;
    }

    /**
     * Returns the cells covered by both this rectangle and another one.
     *
     * @param other the other rectangle
     * @return the overlap, which is empty if the rectangles do not overlap
     */
    public IntRectangle intersection(IntRectangle other) {
        int left = Math.max(x, other.x);
        int top = Math.max(y, other.y);
        int right = Math.min(x + width, other.x + other.width);
        int bottom = Math.min(y + height, other.y + other.height);
        return new IntRectangle(left, top, Math.max(0, right - left), Math.max(0, bottom - top));
    }

    /**
     * Returns the smallest rectangle that contains this rectangle and another one. An empty
     * rectangle contributes nothing.
     *
     * @param other the other rectangle
     * @return the bounding rectangle of both
     */
    public IntRectangle union(IntRectangle other) {
        if (other.isEmpty()) {
            return this;
        }
        if (isEmpty()) {
            return other;
        }
        int left = Math.min(x, other.x);
        int top = Math.min(y, other.y);
        int right = Math.max(x + width, other.x + other.width);
        int bottom = Math.max(y + height, other.y + other.height);
        return new IntRectangle(left, top, right - left, bottom - top);
    }
}
