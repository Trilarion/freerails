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

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Lends the arrays for the calculation of a block, which are used again for the next one, and
 * calculates with whole grids of numbers. Not safe for use by several threads.
 */
final class Grids {

    /** The arrays that are free, by length. */
    private final Map<Integer, Deque<float[]>> free = new HashMap<>();
    private final List<float[]> lent = new ArrayList<>();
    /** The width for which the arrays were lent since the last reset. */
    private int blockWidth;

    /**
     * Takes back all arrays for the next block. If it has another size, the arrays are not needed
     * any more.
     *
     * @param width the width of the next block in pixels
     */
    void reset(int width) {
        if (width == blockWidth) {
            lent.forEach(this::keep);
        } else {
            free.clear();
            blockWidth = width;
        }
        lent.clear();
    }

    /**
     * Takes back an array before the block is finished.
     *
     * @param array the array, which the caller must not use any more
     */
    void release(float[] array) {
        for (int i = lent.size() - 1; i >= 0; i--) {
            if (lent.get(i) == array) {
                lent.remove(i);
                keep(array);
                return;
            }
        }
        throw new IllegalArgumentException("The array is not lent.");
    }

    /**
     * Keeps an array to lend it again.
     *
     * @param array the array
     */
    private void keep(float[] array) {
        free.computeIfAbsent(array.length, length -> new ArrayDeque<>()).push(array);
    }

    /**
     * Lends an array.
     *
     * @param length its length
     * @return an array with any content
     */
    float[] any(int length) {
        Deque<float[]> fitting = free.get(length);
        float[] array = fitting == null || fitting.isEmpty() ? new float[length] : fitting.pop();
        lent.add(array);
        return array;
    }

    /**
     * Lends an array.
     *
     * @param length its length
     * @return an array of zeros
     */
    float[] zeros(int length) {
        return filled(length, 0);
    }

    /**
     * Lends an array.
     *
     * @param length its length
     * @param value the content
     * @return an array of this value
     */
    float[] filled(int length, float value) {
        float[] array = any(length);
        Arrays.fill(array, value);
        return array;
    }

    /**
     * Enlarges a grid, with values in between.
     *
     * @param coarse the grid, whose points cover the result and one more in each direction
     * @param columns the columns of the grid
     * @param step the number of pixels between two points
     * @param width the width and height of the result
     * @return the enlarged grid
     */
    float[] enlarge(float[] coarse, int columns, int step, int width) {
        float[] result = any(width * width);
        if (step == 1) {
            for (int y = 0; y < width; y++) {
                System.arraycopy(coarse, y * columns, result, y * width, width);
            }
            return result;
        }
        float inverse = 1f / step;
        float[] line = new float[columns];
        for (int y = 0; y < width; y++) {
            int row = y / step;
            float share = (y - row * step) * inverse;
            int start = row * columns;
            for (int i = 0; i < columns; i++) {
                line[i] = coarse[start + i] + (coarse[start + columns + i] - coarse[start + i]) * share;
            }
            int pixel = y * width;
            for (int i = 0; i * step < width; i++) {
                float value = line[i];
                float slope = (line[i + 1] - value) * inverse;
                int end = Math.min(step, width - i * step);
                for (int x = 0; x < end; x++) {
                    result[pixel++] = value + slope * x;
                }
            }
        }
        return result;
    }

    /**
     * Blurs a square grid.
     *
     * @param grid the grid
     * @param radius how far the blur reaches
     * @param width the width and height of the grid
     * @return the blurred grid
     */
    float[] blur(float[] grid, int radius, int width) {
        float[] rows = any(width * width);
        float[] result = any(width * width);
        float share = 1f / (2 * radius + 1);
        // a running sum along each row, then along all columns at once
        for (int y = 0; y < width; y++) {
            float sum = 0;
            int start = y * width;
            for (int x = -radius; x <= radius; x++) {
                sum += grid[start + Math.clamp(x, 0, width - 1)];
            }
            for (int x = 0; x < width; x++) {
                rows[start + x] = sum * share;
                sum += grid[start + Math.min(width - 1, x + radius + 1)] - grid[start + Math.max(0, x - radius)];
            }
        }
        float[] sums = new float[width];
        for (int y = -radius; y <= radius; y++) {
            int start = Math.clamp(y, 0, width - 1) * width;
            for (int x = 0; x < width; x++) {
                sums[x] += rows[start + x];
            }
        }
        for (int y = 0; y < width; y++) {
            int start = y * width;
            int next = Math.min(width - 1, y + radius + 1) * width;
            int last = Math.max(0, y - radius) * width;
            for (int x = 0; x < width; x++) {
                result[start + x] = sums[x] * share;
                sums[x] += rows[next + x] - rows[last + x];
            }
        }
        release(rows);
        return result;
    }

    /**
     * Blurs a square grid twice, which gives a rounder result.
     *
     * @param grid the grid
     * @param radius how far each blur reaches
     * @param width the width and height of the grid
     * @return the blurred grid
     */
    float[] blurTwice(float[] grid, int radius, int width) {
        float[] once = blur(grid, radius, width);
        float[] result = blur(once, radius, width);
        release(once);
        return result;
    }
}
