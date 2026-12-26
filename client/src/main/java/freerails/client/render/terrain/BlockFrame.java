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

import freerails.client.render.asset.ZoomLevel;

import java.awt.geom.AffineTransform;

/**
 * Where a block lies and how its pixels relate to the map. The block is calculated with a margin,
 * so that blurred and overlapping things continue into the next block. Things are drawn in units,
 * of which a tile has {@value #TILE} at every zoom level.
 */
final class BlockFrame {

    /** The width and height of a tile in units. */
    static final int TILE = 48;
    /** The width and height of a finished block in pixels. */
    static final int SIZE = 384;
    /** The margin of the calculation, in tiles. */
    static final int PADDING = 2;

    /** The zoom level. */
    final ZoomLevel zoom;
    /** The pixels per unit. */
    final double scale;
    /** Whether this is the farthest zoom level, which shows symbols instead of details. */
    final boolean far;
    /** Whether this is the closest zoom level. */
    final boolean close;
    /** How much larger trees and houses are drawn, so that they remain visible from farther away. */
    final double treeSize;
    final double houseSize;
    /** The first column and row with the margin. */
    final int left;
    final int top;
    /** The number of columns, which is the number of rows, with the margin. */
    final int tiles;
    /** The width and height with the margin, in pixels. */
    final int width;
    /** The margin in pixels. */
    final int padding;

    /**
     * Creates the frame of a block.
     *
     * @param zoom the zoom level
     * @param x the first column of the block
     * @param y the first row of the block
     */
    BlockFrame(ZoomLevel zoom, int x, int y) {
        this.zoom = zoom;
        scale = zoom.tileSize() / (double) TILE;
        far = zoom == ZoomLevel.FAR;
        close = zoom == ZoomLevel.CLOSE;
        treeSize = far ? 1.9 : close ? 1 : 1.25;
        houseSize = far ? 1.8 : close ? 1 : 1.25;
        left = x - PADDING;
        top = y - PADDING;
        tiles = tilesPerBlock(zoom) + 2 * PADDING;
        width = tiles * zoom.tileSize();
        padding = PADDING * zoom.tileSize();
    }

    /**
     * Returns the number of tiles of a block in each direction.
     *
     * @param zoom the zoom level
     * @return the number of tiles
     */
    static int tilesPerBlock(ZoomLevel zoom) {
        return SIZE / zoom.tileSize();
    }

    /**
     * Returns the column at a pixel.
     *
     * @param x the pixel, with the margin
     * @return the horizontal position on the map in tiles
     */
    double tileX(int x) {
        return (x + 0.5) / scale / TILE + left;
    }

    /**
     * Returns the row at a pixel.
     *
     * @param y the pixel, with the margin
     * @return the vertical position on the map in tiles
     */
    double tileY(int y) {
        return (y + 0.5) / scale / TILE + top;
    }

    /**
     * Returns the pixel at a place, or the nearest one.
     *
     * @param x the horizontal position on the map in units
     * @param y the vertical position on the map in units
     * @return the index of the pixel, with the margin
     */
    int pixel(double x, double y) {
        return Math.clamp((int) ((y - top * TILE) * scale), 0, width - 1) * width
                + Math.clamp((int) ((x - left * TILE) * scale), 0, width - 1);
    }

    /**
     * Returns the transformation from units on the map to the pixels with the margin.
     *
     * @return the transformation
     */
    AffineTransform paddedView() {
        AffineTransform view = AffineTransform.getScaleInstance(scale, scale);
        view.translate(-left * TILE, -top * TILE);
        return view;
    }

    /**
     * Returns the transformation from units on the map to the pixels of the finished block.
     *
     * @return the transformation
     */
    AffineTransform blockView() {
        AffineTransform view = AffineTransform.getScaleInstance(scale, scale);
        view.translate(-(left + PADDING) * TILE, -(top + PADDING) * TILE);
        return view;
    }
}
