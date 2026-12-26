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
 * Random-looking numbers that depend only on a position and a seed, so that everything drawn from
 * them is the same in every block and at every time.
 */
final class Noise {

    /** Hidden: only static methods. */
    private Noise() {}

    /**
     * Returns the number of a grid point.
     *
     * @param x the column
     * @param y the row
     * @param seed tells different uses apart
     * @return a number from 0 to 1
     */
    static double at(int x, int y, int seed) {
        int n = x * 374761393 + y * 668265263 + seed * 1274126177;
        n = (n ^ (n >>> 13)) * 1274126177;
        n ^= n >>> 16;
        return (n & 0x7fffffff) * 4.656612875245797E-10;
    }

    /**
     * Returns noise that changes smoothly between the grid points.
     *
     * @param x the horizontal position
     * @param y the vertical position
     * @param seed tells different uses apart
     * @return a number from 0 to 1
     */
    static double smooth(double x, double y, int seed) {
        int column = (int) Math.floor(x);
        int row = (int) Math.floor(y);
        double a = x - column;
        double b = y - row;
        a = a * a * a * (a * (a * 6 - 15) + 10);
        b = b * b * b * (b * (b * 6 - 15) + 10);
        return (at(column, row, seed) * (1 - a) + at(column + 1, row, seed) * a) * (1 - b)
                + (at(column, row + 1, seed) * (1 - a) + at(column + 1, row + 1, seed) * a) * b;
    }

    /**
     * Returns a sum of ever finer smooth noise.
     *
     * @param x the horizontal position
     * @param y the vertical position
     * @param seed tells different uses apart
     * @param octaves the number of summands, each half as strong and twice as fine as the one before
     * @return a number from 0 to 1
     */
    static double fractal(double x, double y, int seed, int octaves) {
        double sum = 0;
        double amplitude = 0.5;
        double total = 0;
        for (int i = 0; i < octaves; i++) {
            sum += amplitude * smooth(x, y, seed + i);
            total += amplitude;
            amplitude *= 0.5;
            // turning the grid hides its directions
            double turned = x * 1.6 - y * 1.2;
            y = x * 1.2 + y * 1.6;
            x = turned;
        }
        return sum / total;
    }

    /**
     * Returns fractal noise with sharp crests, like mountain ridges.
     *
     * @param x the horizontal position
     * @param y the vertical position
     * @param seed tells different uses apart
     * @param octaves the number of summands
     * @return a number from 0 to 1
     */
    static double ridges(double x, double y, int seed, int octaves) {
        double sum = 0;
        double amplitude = 0.5;
        double total = 0;
        for (int i = 0; i < octaves; i++) {
            double crest = 1 - Math.abs(2 * smooth(x, y, seed + i) - 1);
            sum += amplitude * crest * crest;
            total += amplitude;
            amplitude *= 0.45;
            double turned = x * 1.6 - y * 1.2;
            y = x * 1.2 + y * 1.6;
            x = turned;
        }
        return sum / total;
    }

    /**
     * Returns fractal noise that repeats itself, for textures that continue at their edges.
     *
     * @param x the horizontal position
     * @param y the vertical position
     * @param seed tells different uses apart
     * @param octaves the number of summands
     * @param columns the horizontal distance after which the noise repeats
     * @param rows the vertical distance after which the noise repeats
     * @return a number from 0 to 1
     */
    static double repeating(double x, double y, int seed, int octaves, int columns, int rows) {
        double sum = 0;
        double amplitude = 0.5;
        double total = 0;
        for (int i = 0; i < octaves; i++) {
            sum += amplitude * repeatingOctave(x + i * 0.37, y + i * 0.61, seed + i, columns, rows);
            total += amplitude;
            amplitude *= 0.5;
            x *= 2;
            y *= 2;
            columns *= 2;
            rows *= 2;
        }
        return sum / total;
    }

    /**
     * Returns one summand of the repeating noise.
     *
     * @param x the horizontal position
     * @param y the vertical position
     * @param seed tells different uses apart
     * @param columns the horizontal distance after which the noise repeats
     * @param rows the vertical distance after which the noise repeats
     * @return a number from 0 to 1
     */
    private static double repeatingOctave(double x, double y, int seed, int columns, int rows) {
        int column = (int) Math.floor(x);
        int row = (int) Math.floor(y);
        double a = x - column;
        double b = y - row;
        a = a * a * (3 - 2 * a);
        b = b * b * (3 - 2 * b);
        int left = Math.floorMod(column, columns);
        int right = Math.floorMod(column + 1, columns);
        int top = Math.floorMod(row, rows);
        int bottom = Math.floorMod(row + 1, rows);
        return (at(left, top, seed) * (1 - a) + at(right, top, seed) * a) * (1 - b)
                + (at(left, bottom, seed) * (1 - a) + at(right, bottom, seed) * a) * b;
    }

    /**
     * Returns how far a value is between two limits, with a soft start and end.
     *
     * @param from the limit at which the result is 0
     * @param to the limit at which the result is 1
     * @param value the value
     * @return a number from 0 to 1
     */
    static double step(double from, double to, double value) {
        double t = Math.clamp((value - from) / (to - from), 0.0, 1.0);
        return t * t * (3 - 2 * t);
    }
}
