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
 * The slowly changing properties of the ground of a block, calculated every few pixels only: how
 * much of each terrain there is around a place. The tiles are looked up at a place that noise
 * shifts a little, which turns their straight borders into natural ones.
 */
final class CoarseFields {

    /** The index of each kind of cover. */
    static final int CLEAR = 0;
    static final int JUNGLE = 1;
    static final int DESERT = 2;
    static final int FARM = 3;
    /** The index of each land form; flat land is the first. */
    static final int HILLS = 1;
    static final int FOOTHILLS = 2;
    static final int MOUNTAINS = 3;

    /** How far noise shifts the places, in tiles. */
    private static final double WARP = 0.56;
    /** The tiles looked at in each direction, and how many that are in a row. */
    private static final int REACH = 3;
    private static final int REACHED = 2 * REACH + 1;
    /** The inverse widths of the bell curves by which tiles count less with their distance. */
    private static final double NEAR = 1 / 0.2738;
    private static final double SLOPE = 1 / 0.42;
    private static final double DRY = 1 / 0.75;
    private static final double WIDE = 1 / 3.38;

    /** The pixels between two points, and the points in a row and in a column. */
    final int step;
    final int columns;
    /** The strength of each cover and each land form, the strongest being 1. */
    final float[][] cover = new float[4][];
    final float[][] form = new float[4][];
    /** The share of desert with a frayed edge. */
    final float[] desertEdge;
    /** The share of sea near a place and in a wider area. */
    final float[] sea;
    final float[] wideSea;
    /** How high the ground is, from 0 to 1. */
    final float[] height;
    /** Large patches of slightly different color. */
    final float[] variation;
    /** Long waves of the sea. */
    final float[] swell;
    /** How far noise shifts the rivers, in pixels. */
    final float[] shiftX;
    final float[] shiftY;
    /** The stains of old paper. */
    final float[] paper;

    private final TerrainSnapshot terrain;
    private final BlockFrame frame;
    private final BlockContent content;
    private final double[][] weightsX = new double[4][REACHED];
    private final double[][] weightsY = new double[4][REACHED];
    /** For each tile whether all tiles around it are the same: 0 not known, 1 yes, 2 no. */
    private final byte[] uniform;
    private final int uniformColumns;

    /**
     * Calculates the fields of a block.
     *
     * @param terrain the terrain
     * @param frame the block
     * @param content what the block contains
     * @param vintage whether the block looks like an old map
     * @param grids lends the arrays
     */
    CoarseFields(TerrainSnapshot terrain, BlockFrame frame, BlockContent content, boolean vintage, Grids grids) {
        this.terrain = terrain;
        this.frame = frame;
        this.content = content;
        step = frame.close ? 6 : frame.far ? 3 : 4;
        columns = frame.width / step + 2;
        int points = columns * columns;
        for (int i = 0; i < 4; i++) {
            cover[i] = grids.zeros(points);
            form[i] = grids.zeros(points);
        }
        desertEdge = grids.zeros(points);
        sea = grids.zeros(points);
        wideSea = grids.zeros(points);
        height = grids.zeros(points);
        variation = grids.any(points);
        swell = grids.any(points);
        shiftX = grids.zeros(points);
        shiftY = grids.zeros(points);
        paper = grids.zeros(points);
        uniformColumns = frame.tiles + 12;
        uniform = new byte[uniformColumns * uniformColumns];
        for (int row = 0; row < columns; row++) {
            for (int column = 0; column < columns; column++) {
                int i = row * columns + column;
                double x = frame.tileX(column * step);
                double y = frame.tileY(row * step);
                decorate(i, x, y, vintage);
                if (content.onlySea()) {
                    markSea(i);
                } else {
                    double shiftedX = x - 0.5 + (Noise.fractal((x - 0.5) * 1.3, (y - 0.5) * 1.3, 11, 3) - 0.5) * WARP;
                    double shiftedY = y - 0.5 + (Noise.fractal((x - 0.5) * 1.3, (y - 0.5) * 1.3, 51, 3) - 0.5) * WARP;
                    mixTiles(i, shiftedX, shiftedY);
                }
            }
        }
    }

    /**
     * Calculates what does not depend on the terrain.
     *
     * @param i the point
     * @param x its horizontal position in tiles
     * @param y its vertical position in tiles
     * @param vintage whether the block looks like an old map
     */
    private void decorate(int i, double x, double y, boolean vintage) {
        variation[i] = (float) Noise.fractal(x * 0.45, y * 0.45, 1, 3);
        if (content.sea()) {
            swell[i] = (float) (Math.sin((x * 0.55 + y * 1.5 + Noise.fractal(x * 0.5, y * 0.5, 14, 3) * 3.4) * 4.2)
                    * 0.022 * Math.min(1, frame.scale * 1.6));
        }
        if (vintage) {
            paper[i] = (float) ((Noise.fractal(x * 1.2, y * 1.2, 71, 4) - 0.5) * 0.13);
        }
        if (content.river()) {
            shiftX[i] = (float) ((Noise.fractal(x * 1.8, y * 1.8, 301, 3) - 0.5) * 24 * frame.scale);
            shiftY[i] = (float) ((Noise.fractal(x * 1.8, y * 1.8, 302, 3) - 0.5) * 24 * frame.scale);
        }
    }

    /**
     * Makes a point open sea.
     *
     * @param i the point
     */
    private void markSea(int i) {
        sea[i] = 1;
        wideSea[i] = 1;
        cover[CLEAR][i] = 1;
        form[0][i] = 1;
    }

    /**
     * Mixes the tiles around a place.
     *
     * @param i the point
     * @param x the shifted horizontal position, 0 being the center of the first tile
     * @param y the shifted vertical position
     */
    private void mixTiles(int i, double x, double y) {
        int tileX = (int) Math.round(x);
        int tileY = (int) Math.round(y);
        TerrainKind center = terrain.kindAt(tileX, tileY);
        if (isUniform(tileX, tileY)) {
            switch (center) {
                case OCEAN -> {
                    markSea(i);
                    return;
                }
                case CLEAR, JUNGLE, FARM -> {
                    cover[center == TerrainKind.JUNGLE ? JUNGLE : center == TerrainKind.FARM ? FARM : CLEAR][i] = 1;
                    form[0][i] = 1;
                    return;
                }
                default -> {
                    // the others are mixed as usual
                }
            }
        }
        for (int d = -REACH; d <= REACH; d++) {
            double dx = tileX + d - x;
            double dy = tileY + d - y;
            weigh(weightsX, d + REACH, dx * dx);
            weigh(weightsY, d + REACH, dy * dy);
        }
        double landSum = 0;
        double slopeSum = 0;
        double seaSum = 0;
        double nearSum = 0;
        double wideSeaSum = 0;
        double wideSum = 0;
        double drySum = 0;
        double dryTotal = 1e-9;
        double clear = 0;
        double jungle = 0;
        double desert = 0;
        double farm = 0;
        double flat = 0;
        double hills = 0;
        double foothills = 0;
        double mountains = 0;
        for (int row = 0; row < REACHED; row++) {
            for (int column = 0; column < REACHED; column++) {
                TerrainKind kind = terrain.kindAt(tileX + column - REACH, tileY + row - REACH);
                double wide = weightsX[3][column] * weightsY[3][row];
                wideSum += wide;
                boolean isSea = kind.isSea();
                if (isSea) {
                    wideSeaSum += wide;
                }
                if (column == 0 || row == 0 || column == REACHED - 1 || row == REACHED - 1) {
                    continue;
                }
                double near = weightsX[0][column] * weightsY[0][row];
                nearSum += near;
                if (isSea) {
                    seaSum += near;
                    continue;
                }
                double slope = weightsX[1][column] * weightsY[1][row];
                landSum += slope;
                boolean isRiver = kind.isRiver();
                if (kind == TerrainKind.HILLS) {
                    hills += near;
                    slopeSum += slope * 0.4;
                } else if (kind == TerrainKind.FOOTHILLS) {
                    foothills += near;
                    slopeSum += slope * 0.66;
                } else if (kind == TerrainKind.MOUNTAIN) {
                    mountains += near;
                    slopeSum += slope;
                } else if (!isRiver) {
                    flat += near;
                }
                double dry = weightsX[2][column] * weightsY[2][row];
                dryTotal += dry;
                boolean isDry = kind.isDry();
                if (isDry) {
                    drySum += dry;
                    desert += near;
                } else if (kind == TerrainKind.LUMBER_MILL) {
                    // a clearing in the woods
                    clear += near * 0.45;
                    jungle += near * 0.55;
                } else if (kind == TerrainKind.JUNGLE) {
                    jungle += near;
                } else if (kind == TerrainKind.FARM) {
                    farm += near;
                } else if (!isRiver) {
                    clear += near;
                }
            }
        }
        store(cover, i, clear, jungle, desert, farm);
        store(form, i, flat, hills, foothills, mountains);
        if (drySum > 0) {
            desertEdge[i] = (float) Noise.step(0.16, 0.84,
                    drySum / dryTotal + (Noise.fractal(x * 5, y * 5, 831, 3) - 0.5) * 0.42);
        }
        sea[i] = (float) (seaSum / nearSum);
        wideSea[i] = (float) (wideSeaSum / wideSum);
        height[i] = (float) (slopeSum / Math.max(landSum, 0.05));
    }

    /**
     * Calculates how much a tile counts because of its distance in one direction.
     *
     * @param weights the weights by purpose and tile
     * @param tile the tile
     * @param squaredDistance the square of the distance
     */
    private static void weigh(double[][] weights, int tile, double squaredDistance) {
        if (tile > 0 && tile < REACHED - 1) {
            weights[0][tile] = Math.exp(-squaredDistance * NEAR);
            weights[1][tile] = Math.exp(-squaredDistance * SLOPE);
            weights[2][tile] = Math.exp(-squaredDistance * DRY);
        }
        weights[3][tile] = Math.exp(-squaredDistance * WIDE);
    }

    /**
     * Stores four strengths in relation to the largest. If all are zero, the first counts.
     *
     * @param fields the fields
     * @param i the point
     * @param first the first strength
     * @param second the second strength
     * @param third the third strength
     * @param fourth the fourth strength
     */
    private static void store(float[][] fields, int i, double first, double second, double third, double fourth) {
        double largest = Math.max(Math.max(first, second), Math.max(third, fourth));
        if (largest < 1e-8) {
            first = 1;
            largest = 1;
        }
        fields[0][i] = (float) (first / largest);
        fields[1][i] = (float) (second / largest);
        fields[2][i] = (float) (third / largest);
        fields[3][i] = (float) (fourth / largest);
    }

    /**
     * Returns whether all tiles that count at a tile are the same.
     *
     * @param tileX the column
     * @param tileY the row
     * @return whether nothing needs to be mixed
     */
    private boolean isUniform(int tileX, int tileY) {
        int cell = (tileY - frame.top + 6) * uniformColumns + tileX - frame.left + 6;
        if (uniform[cell] == 0) {
            uniform[cell] = (byte) (compareAround(tileX, tileY) ? 1 : 2);
        }
        return uniform[cell] == 1;
    }

    /**
     * Compares a tile with those around it.
     *
     * @param tileX the column
     * @param tileY the row
     * @return whether all are the same
     */
    private boolean compareAround(int tileX, int tileY) {
        TerrainKind center = terrain.kindAt(tileX, tileY);
        for (int dy = -REACH; dy <= REACH; dy++) {
            for (int dx = -REACH; dx <= REACH; dx++) {
                if (terrain.kindAt(tileX + dx, tileY + dy) != center) {
                    return false;
                }
            }
        }
        return true;
    }
}
