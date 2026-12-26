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
 * The properties of the ground for each pixel of a block and its margin, from which the ground is
 * colored and by which trees and other things find their place.
 */
final class TerrainFields {

    /** What the block contains. */
    final BlockContent content;
    /** The share of each cover, together 1. */
    final float[] clear;
    final float[] jungle;
    final float[] desert;
    final float[] farm;
    /** The share of each land form; the rest is flat. */
    final float[] hills;
    final float[] foothills;
    final float[] mountains;
    /** How far a place is from the plain towards the mountains, from 0 to 1. */
    final float[] slope;
    /** How much a place belongs to the sea, the coast being at 0.5; and the same more widely. */
    final float[] sea;
    final float[] wideSea;
    /** Large patches of slightly different color, from 0 to 1. */
    final float[] variation;
    /** Long waves of the sea and the stains of old paper, or {@code null} if there are none. */
    final float[] swell;
    final float[] paper;
    /** How much a place is river, near a river, and in the wider area of one. */
    final float[] river;
    final float[] bank;
    final float[] wideRiver;
    /** The mud that rivers carry into the sea. */
    final float[] mud;
    /** The distances to the sea and to the land in units. */
    final float[] toSea;
    final float[] toLand;
    /** The height of hills and mountains and the light on them. */
    final float[] height;
    final float[] light;

    private final BlockFrame frame;

    /**
     * Calculates the fields of a block. They are valid until the grids are reset.
     *
     * @param terrain the terrain
     * @param frame the block
     * @param vintage whether the block looks like an old map
     * @param grids lends the arrays
     */
    TerrainFields(TerrainSnapshot terrain, BlockFrame frame, boolean vintage, Grids grids) {
        this.frame = frame;
        content = BlockContent.of(terrain, frame);
        int width = frame.width;
        int pixels = width * width;
        CoarseFields coarse = new CoarseFields(terrain, frame, content, vintage, grids);
        variation = enlarge(coarse, coarse.variation, grids);
        swell = content.sea() ? enlarge(coarse, coarse.swell, grids) : null;
        paper = vintage ? enlarge(coarse, coarse.paper, grids) : null;
        sea = enlarge(coarse, coarse.sea, grids);
        wideSea = enlarge(coarse, coarse.wideSea, grids);
        slope = enlarge(coarse, coarse.height, grids);
        mud = grids.zeros(pixels);

        clear = enlarge(coarse, coarse.cover[CoarseFields.CLEAR], grids);
        jungle = enlarge(coarse, coarse.cover[CoarseFields.JUNGLE], grids);
        desert = enlarge(coarse, coarse.cover[CoarseFields.DESERT], grids);
        farm = enlarge(coarse, coarse.cover[CoarseFields.FARM], grids);
        if (!content.onlySea()) {
            float[] desertEdge = content.dry() ? enlarge(coarse, coarse.desertEdge, grids) : null;
            sharpenCover(desertEdge, vintage);
            if (desertEdge != null) {
                grids.release(desertEdge);
            }
        }
        if (content.high()) {
            hills = enlarge(coarse, coarse.form[CoarseFields.HILLS], grids);
            foothills = enlarge(coarse, coarse.form[CoarseFields.FOOTHILLS], grids);
            mountains = enlarge(coarse, coarse.form[CoarseFields.MOUNTAINS], grids);
            float[] flat = enlarge(coarse, coarse.form[0], grids);
            sharpenForms(flat);
            grids.release(flat);
        } else {
            hills = grids.zeros(pixels);
            foothills = hills;
            mountains = hills;
        }

        if (content.river()) {
            Rivers rivers = new Rivers(terrain, frame, vintage);
            float[] shiftX = enlarge(coarse, coarse.shiftX, grids);
            float[] shiftY = enlarge(coarse, coarse.shiftY, grids);
            river = rivers.bent(shiftX, shiftY, grids);
            grids.release(shiftX);
            grids.release(shiftY);
            int near = (int) Math.max(1, Math.round(4 * frame.scale));
            int far = (int) Math.round(11 * frame.scale);
            bank = grids.blurTwice(river, near, width);
            wideRiver = grids.blurTwice(river, far, width);
            rivers.mouths().forEach(this::openMouth);
        } else {
            river = grids.zeros(pixels);
            bank = river;
            wideRiver = river;
        }

        if (content.sea() && !content.onlySea()) {
            toSea = Coast.distances(sea, true, width, frame.scale, grids);
            toLand = Coast.distances(sea, false, width, frame.scale, grids);
        } else {
            toSea = grids.filled(pixels, content.sea() ? 0 : Coast.NONE);
            toLand = grids.filled(pixels, content.sea() ? Coast.NONE : 0);
        }

        if (content.high()) {
            Relief relief = new Relief(terrain, frame, this, grids);
            height = relief.height;
            light = relief.light;
        } else {
            height = grids.zeros(pixels);
            light = height;
        }
    }

    /**
     * Returns whether a pixel is dry land.
     *
     * @param pixel the pixel
     * @return whether it is neither sea nor river
     */
    boolean isLand(int pixel) {
        return sea[pixel] < 0.42f && bank[pixel] < 0.12;
    }

    /**
     * Enlarges a coarse field.
     *
     * @param coarse the coarse fields
     * @param field one of them
     * @param grids lends the array
     * @return the field for each pixel
     */
    private float[] enlarge(CoarseFields coarse, float[] field, Grids grids) {
        return grids.enlarge(field, coarse.columns, coarse.step, frame.width);
    }

    /**
     * Narrows the transitions between the covers and brings their shares to a sum of 1.
     *
     * @param desertEdge the share of desert with a wide, frayed transition, or {@code null} for no desert
     * @param vintage whether the transitions stay softer
     */
    private void sharpenCover(float[] desertEdge, boolean vintage) {
        for (int i = 0; i < clear.length; i++) {
            float a = narrow(clear[i], vintage);
            float b = narrow(jungle[i], vintage);
            float c = narrow(desert[i], vintage);
            float d = narrow(farm[i], vintage);
            float factor = 1 / (a + b + c + d);
            a *= factor;
            c *= factor;
            if (desertEdge != null && desertEdge[i] > 0) {
                float open = a + c;
                c = open * desertEdge[i];
                a = open - c;
            }
            clear[i] = a;
            jungle[i] = b * factor;
            desert[i] = c;
            farm[i] = d * factor;
        }
    }

    /**
     * Raises a strength to the 5th or 9th power.
     *
     * @param value the strength, at most 1
     * @param vintage whether the 5th power is enough
     * @return the power
     */
    private static float narrow(float value, boolean vintage) {
        if (value >= 1) {
            return 1;
        }
        if (value < 0.05f) {
            return 0;
        }
        float square = value * value;
        float fourth = square * square;
        return vintage ? fourth * value : fourth * fourth * value;
    }

    /**
     * Narrows the transitions between the land forms.
     *
     * @param flat the strength of flat land
     */
    private void sharpenForms(float[] flat) {
        for (int i = 0; i < flat.length; i++) {
            if (flat[i] >= 1 && hills[i] + foothills[i] + mountains[i] == 0) {
                continue;
            }
            float a = narrowForm(flat[i]);
            float b = narrowForm(hills[i]);
            float c = narrowForm(foothills[i]);
            float d = narrowForm(mountains[i]);
            float factor = 1 / (a + b + c + d);
            hills[i] = b * factor;
            foothills[i] = c * factor;
            mountains[i] = d * factor;
        }
    }

    /**
     * Raises a strength to the power of 2.5.
     *
     * @param value the strength
     * @return the power, from 0 to 1
     */
    private static float narrowForm(float value) {
        return value <= 0 ? 0 : value >= 1 ? 1 : value * value * (float) Math.sqrt(value);
    }

    /**
     * Builds the land of a delta into the sea and lets mud flow from it.
     *
     * @param mouth the mouth of a river
     */
    private void openMouth(Rivers.Mouth mouth) {
        double x = mouth.x() + mouth.towardsX() * 7;
        double y = mouth.y() + mouth.towardsY() * 7;
        add(sea, x, y, 17, -0.5);
        raise(mud, x + mouth.towardsX() * 20, y + mouth.towardsY() * 20, 42, 0.8);
        if (!frame.close) {
            return;
        }
        // two islands between the arms
        for (int side = -1; side <= 1; side += 2) {
            double angle = side * 0.42;
            double towardsX = mouth.towardsX() * Math.cos(angle) - mouth.towardsY() * Math.sin(angle);
            double towardsY = mouth.towardsX() * Math.sin(angle) + mouth.towardsY() * Math.cos(angle);
            double distance = 36 + 6 * side;
            add(sea, mouth.x() + towardsX * distance, mouth.y() + towardsY * distance, 4.6, -0.85);
        }
    }

    /**
     * Adds a round hump to a field.
     *
     * @param field the field
     * @param x the horizontal position of the center in units
     * @param y the vertical position of the center in units
     * @param radius the radius in units
     * @param amount what is added at the center
     */
    private void add(float[] field, double x, double y, double radius, double amount) {
        forEachPixelAround(x, y, radius, (pixel, share) -> field[pixel] = (float) (field[pixel] + amount * share));
    }

    /**
     * Raises a field to at least a round hump.
     *
     * @param field the field
     * @param x the horizontal position of the center in units
     * @param y the vertical position of the center in units
     * @param radius the radius in units
     * @param amount the value at the center
     */
    private void raise(float[] field, double x, double y, double radius, double amount) {
        forEachPixelAround(x, y, radius, (pixel, share) -> field[pixel] = (float) Math.max(field[pixel], amount * share));
    }

    /**
     * Visits the pixels of a round hump.
     *
     * @param x the horizontal position of the center in units
     * @param y the vertical position of the center in units
     * @param radius the radius in units
     * @param visitor gets each pixel and the height of the hump there, from 0 to 1
     */
    private void forEachPixelAround(double x, double y, double radius, PixelVisitor visitor) {
        double centerX = (x - frame.left * BlockFrame.TILE) * frame.scale;
        double centerY = (y - frame.top * BlockFrame.TILE) * frame.scale;
        double size = radius * frame.scale;
        int reach = (int) Math.ceil(size * 3);
        for (int row = Math.max(0, (int) centerY - reach); row <= Math.min(frame.width - 1, centerY + reach); row++) {
            for (int column = Math.max(0, (int) centerX - reach);
                 column <= Math.min(frame.width - 1, centerX + reach); column++) {
                double dx = column - centerX;
                double dy = row - centerY;
                visitor.visit(row * frame.width + column, Math.exp(-(dx * dx + dy * dy) / (2 * size * size)));
            }
        }
    }

    /** Does something with a pixel of a hump. */
    @FunctionalInterface
    private interface PixelVisitor {

        /**
         * Visits a pixel.
         *
         * @param pixel the pixel
         * @param share the height of the hump there, from 0 to 1
         */
        void visit(int pixel, double share);
    }
}
