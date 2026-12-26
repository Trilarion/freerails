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
 * The height of hills and mountains and the light that falls on them from the north-west. At the
 * closest zoom level it is calculated for every second pixel only.
 */
final class Relief {

    /** The height of each pixel. */
    final float[] height;
    /** How much lighter each pixel is, or darker if negative. */
    final float[] light;

    private final TerrainSnapshot terrain;
    private final BlockFrame frame;

    /**
     * Calculates the relief of a block with hills.
     *
     * @param terrain the terrain
     * @param frame the block
     * @param fields the fields calculated so far: land forms, height, and rivers
     * @param grids lends the arrays
     */
    Relief(TerrainSnapshot terrain, BlockFrame frame, TerrainFields fields, Grids grids) {
        this.terrain = terrain;
        this.frame = frame;
        int step = frame.close ? 2 : 1;
        int width = frame.width / step + 2;
        int points = width * width;
        float[] raw = grids.zeros(points);
        float[] mountains = grids.zeros(points);
        for (int y = 0; y < width; y++) {
            for (int x = 0; x < width; x++) {
                int pixel = Math.min(frame.width - 1, y * step) * frame.width + Math.min(frame.width - 1, x * step);
                if (fields.hills[pixel] + fields.foothills[pixel] + fields.mountains[pixel] >= 0.01f) {
                    raw[y * width + x] = (float) heightAt(frame.tileX(x * step), frame.tileY(y * step), pixel, fields);
                    mountains[y * width + x] = fields.mountains[pixel];
                }
            }
        }
        smooth(raw, mountains, width, step, grids);
        float[] shade = shade(raw, mountains, width, step, grids);
        light = grids.enlarge(shade, width, step, frame.width);
        height = grids.enlarge(raw, width, step, frame.width);
        grids.release(shade);
        grids.release(raw);
        grids.release(mountains);
    }

    /**
     * Returns the height of a place.
     *
     * @param x the horizontal position in tiles
     * @param y the vertical position in tiles
     * @param pixel the pixel there
     * @param fields the fields
     * @return the height
     */
    private double heightAt(double x, double y, int pixel, TerrainFields fields) {
        float hills = fields.hills[pixel];
        float foothills = fields.foothills[pixel];
        float mountains = fields.mountains[pixel];
        double slope = fields.slope[pixel];
        // rivers flow in valleys, and the hills run out towards the plain
        double damping = (1 - Noise.step(0, 0.7, fields.bank[pixel]) * 0.85) * Noise.step(0.04, 0.5, slope);
        double shiftX = Noise.fractal(x * 0.9, y * 0.9, 81, 2) * 0.8;
        double shiftY = Noise.fractal(x * 0.9, y * 0.9, 85, 2) * 0.8;
        double height = 0;
        if (hills > 0.01) {
            height += hills * (9.5 * domes(x, y) + Noise.fractal(x * 1.6, y * 1.6, 91, 2) * 4);
        }
        if (foothills > 0.01) {
            height += foothills * (5 + 13 * Noise.ridges(x * 1.1 + shiftX * 0.6, y * 1.1 + shiftY * 0.6, 71, 2));
        }
        if (mountains > 0.01) {
            height += mountains * (7
                    + 44 * peaks(x + (shiftX - 0.4) * 0.45, y + (shiftY - 0.4) * 0.45)
                    * (0.8 + 0.3 * Noise.step(0.55, 0.95, slope))
                    + 4 * Noise.ridges(x * 1.7 + shiftX, y * 1.7 + shiftY, 78, 2));
        }
        return height * damping;
    }

    /**
     * Returns the shape of hills: round domes of different size that overlap.
     *
     * @param x the horizontal position in tiles
     * @param y the vertical position in tiles
     * @return the height, about 0 to 1
     */
    private static double domes(double x, double y) {
        x *= 1.25;
        y *= 1.25;
        x += (Noise.fractal(x * 2, y * 2, 826, 3) - 0.5) * 0.7;
        y += (Noise.fractal(x * 2, y * 2, 827, 3) - 0.5) * 0.7;
        int column = (int) Math.floor(x);
        int row = (int) Math.floor(y);
        double highest = 0;
        double sum = 0;
        for (int j = row - 1; j <= row + 1; j++) {
            for (int i = column - 1; i <= column + 1; i++) {
                double dx = x - (i + 0.15 + 0.7 * Noise.at(i, j, 821));
                double dy = y - (j + 0.15 + 0.7 * Noise.at(i, j, 822));
                double radius = 0.62 + 0.3 * Noise.at(i, j, 823);
                double distance = (dx * dx + dy * dy * 1.25) / (radius * radius);
                if (distance < 1) {
                    double dome = (1 - distance) * (1 - distance) * (0.7 + 0.5 * Noise.at(i, j, 824));
                    highest = Math.max(highest, dome);
                    sum += dome;
                }
            }
        }
        return 0.75 * highest + 0.25 * Math.min(1, sum);
    }

    /**
     * Returns the shape of mountains: broad summits with straight flanks and ridges that run down
     * from the top.
     *
     * @param x the horizontal position in tiles
     * @param y the vertical position in tiles
     * @return the height, about 0 to 1
     */
    private double peaks(double x, double y) {
        int column = (int) Math.floor(x);
        int row = (int) Math.floor(y);
        double highest = 0;
        double second = 0;
        for (int j = row - 2; j <= row + 2; j++) {
            for (int i = column - 2; i <= column + 2; i++) {
                if (terrain.kindAt(i, j) != TerrainKind.MOUNTAIN) {
                    continue;
                }
                double dx = x - (i + 0.5 + (Noise.at(i, j, 871) - 0.5) * 0.5);
                double dy = y - (j + 0.5 + (Noise.at(i, j, 872) - 0.5) * 0.5);
                double distance = Math.sqrt(dx * dx + dy * dy);
                double size = Noise.at(i, j, 873);
                size *= size;
                double radius = 1.1 + size;
                if (distance > radius * 1.35) {
                    continue;
                }
                double angle = Math.atan2(dy, dx) / (2 * Math.PI) + Noise.at(i, j, 874);
                double large = zigzag(angle * 5);
                double small = zigzag(angle * 11 + 0.3 * Math.sin(distance * 5));
                double reach = 0.74 + 0.58 * large + 0.2 * small * Math.min(1, distance * 2.5);
                double peak = (1 - distance / radius * reach) * (0.62 + 0.62 * size);
                if (peak > highest) {
                    second = highest;
                    highest = peak;
                } else if (peak > second) {
                    second = peak;
                }
            }
        }
        return highest + 0.12 * second;
    }

    /**
     * Returns a line that goes up and down.
     *
     * @param t the position; the line repeats after 1
     * @return a number from 0 to 1
     */
    private static double zigzag(double t) {
        return Math.abs(2 * (t - Math.floor(t)) - 1);
    }

    /**
     * Rounds the hills but keeps the ridges of the mountains.
     *
     * @param raw the heights, which are changed
     * @param mountains how much each point belongs to a mountain
     * @param width the points in a row
     * @param step the pixels between two points
     * @param grids lends the arrays
     */
    private void smooth(float[] raw, float[] mountains, int width, int step, Grids grids) {
        int radius = Math.max(1, (int) Math.round(2.6 * frame.scale / step));
        float[] soft = grids.blur(raw, 1, width);
        if (!frame.far) {
            float[] rough = soft;
            soft = grids.blurTwice(rough, radius, width);
            grids.release(rough);
        }
        for (int i = 0; i < raw.length; i++) {
            float share = (float) Noise.step(0.25, 0.8, mountains[i]);
            raw[i] = share == 0 ? soft[i] : share == 1 ? raw[i] : raw[i] * share + soft[i] * (1 - share);
        }
        grids.release(soft);
    }

    /**
     * Calculates the light on the slopes and the shadow the mountains cast.
     *
     * @param heights the heights
     * @param mountains how much each point belongs to a mountain
     * @param width the points in a row
     * @param step the pixels between two points
     * @param grids lends the arrays
     * @return how much lighter each point is
     */
    private float[] shade(float[] heights, float[] mountains, int width, int step, Grids grids) {
        int softness = Math.max(1, (int) (5 * frame.scale / step));
        int shift = Math.max(1, (int) (9 * frame.scale / step));
        float[] shadow = grids.blurTwice(mountains, softness, width);
        float[] result = grids.any(width * width);
        double steepness = frame.scale * (frame.far ? 0.8 : 1) / (2 * step);
        for (int y = 0; y < width; y++) {
            for (int x = 0; x < width; x++) {
                int i = y * width + x;
                double slopeX = -(heights[y * width + Math.min(width - 1, x + 1)]
                        - heights[y * width + Math.max(0, x - 1)]) * steepness;
                double slopeY = -(heights[Math.min(width - 1, y + 1) * width + x]
                        - heights[Math.max(0, y - 1) * width + x]) * steepness;
                double value = 0;
                if (slopeX != 0 || slopeY != 0) {
                    double length = Math.sqrt(slopeX * slopeX + slopeY * slopeY + 1);
                    value = (slopeX * -0.55 + slopeY * -0.6 + 0.58) / length - 0.58;
                    value = value < 0 ? -0.5 * Math.tanh(-value / 0.5) : 0.3 * Math.tanh(value / 0.3);
                }
                if (x >= shift && y >= shift) {
                    double cast = shadow[(y - shift) * width + x - shift] - shadow[i];
                    if (cast > 0) {
                        value -= cast * (frame.far ? 0.14 : 0.2);
                    }
                }
                result[i] = (float) value;
            }
        }
        grids.release(shadow);
        return result;
    }
}
