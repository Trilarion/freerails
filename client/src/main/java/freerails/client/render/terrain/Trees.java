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

import java.awt.Graphics2D;
import java.util.Arrays;

/**
 * The places of the trees in a block, whether or not track is in their way. They depend on the
 * terrain only, so they are kept with the ground while track is built.
 */
final class Trees {

    private static final int TILE = BlockFrame.TILE;
    /** The numbers stored for each tree: its pixel with the margin, its position in the block, and its picture. */
    private static final int NUMBERS = 4;

    private int[] trees = new int[1024];
    private int length;

    /**
     * Finds the places.
     *
     * @param frame the block
     * @param fields the properties of the ground
     * @param vintage whether the block looks like an old map, which has fewer trees
     */
    Trees(BlockFrame frame, TerrainFields fields, boolean vintage) {
        double spacing = (vintage ? 15 : 8.5) * frame.treeSize;
        for (int row = (int) (frame.top * TILE / spacing) - 1;
             row * spacing < (frame.top + frame.tiles) * TILE + spacing; row++) {
            for (int column = (int) (frame.left * TILE / spacing) - 1;
                 column * spacing < (frame.left + frame.tiles) * TILE + spacing; column++) {
                double x = (column + Noise.at(column, row, 401) * 0.9 + row % 2 * 0.5) * spacing;
                double y = (row + Noise.at(column, row, 402) * 0.9) * spacing;
                int pixel = frame.pixel(x, y);
                if (!grows(column, row, x, y, pixel, frame, fields, vintage)) {
                    continue;
                }
                double brightness = 0.85 + 0.35 * Noise.fractal(x / TILE, y / TILE, 442, 3)
                        + 0.25 * (Noise.at(column, row, 405) - 0.5);
                add(pixel, (int) Math.round((x - frame.left * TILE) * frame.scale) - frame.padding,
                        (int) Math.round((y - frame.top * TILE) * frame.scale) - frame.padding,
                        TreeSprites.number(Noise.at(column, row, 403), brightness));
            }
        }
        trees = Arrays.copyOf(trees, length);
    }

    /**
     * Returns whether a tree grows at a place: everywhere in the jungle, and now and then on clear
     * land and hills.
     *
     * @param column the number of the place in its row
     * @param row the number of the row
     * @param x the horizontal position in units
     * @param y the vertical position in units
     * @param pixel the pixel
     * @param frame the block
     * @param fields the properties of the ground
     * @param vintage whether the block looks like an old map
     * @return whether there is a tree
     */
    private static boolean grows(int column, int row, double x, double y, int pixel, BlockFrame frame,
                                 TerrainFields fields, boolean vintage) {
        if (!fields.isLand(pixel) || fields.mountains[pixel] > 0.3) {
            return false;
        }
        if (fields.jungle[pixel] > 0.5 && (double) fields.hills[pixel] + fields.foothills[pixel] < 0.4) {
            return true;
        }
        if (fields.clear[pixel] < 0.9) {
            return false;
        }
        double density = (vintage ? 0.05 : 0.045) * frame.treeSize
                * (fields.foothills[pixel] > 0.4 ? 0.35 : fields.hills[pixel] > 0.4 ? 1.5 : 1);
        double grove = Noise.fractal(x / TILE * 0.8, y / TILE * 0.8, 441, 2);
        return Noise.at(column, row, 404) <= density * (grove > 0.55 ? 3 : 0.6);
    }

    /**
     * Adds a tree.
     *
     * @param numbers what is stored
     */
    private void add(int... numbers) {
        if (length + NUMBERS > trees.length) {
            trees = Arrays.copyOf(trees, trees.length * 2);
        }
        System.arraycopy(numbers, 0, trees, length, NUMBERS);
        length += NUMBERS;
    }

    /**
     * Draws the trees where nothing is in their way.
     *
     * @param graphics draws on the pixels of the block
     * @param sprites the pictures
     * @param occupied the pixels, with the margin, on which no tree stands
     */
    void draw(Graphics2D graphics, TreeSprites sprites, boolean[] occupied) {
        for (int i = 0; i < length; i += NUMBERS) {
            if (!occupied[trees[i]]) {
                sprites.draw(graphics, trees[i + 3], trees[i + 1], trees[i + 2]);
            }
        }
    }
}
