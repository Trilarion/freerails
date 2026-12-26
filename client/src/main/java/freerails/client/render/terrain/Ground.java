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

import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;

/**
 * Colors the ground of a block: land, hills, rivers, coast, and sea.
 */
final class Ground {

    private static final int TILE = BlockFrame.TILE;
    /** How far from the coast the lines on the sea of an old map run, in units, by zoom level. */
    private static final double[] COAST_LINES = {4, 9, 15.5, 23.5, 33.5, 46};
    private static final double[] FEWER_COAST_LINES = {6, 15.5, 30};
    private static final double[] FEWEST_COAST_LINES = {9, 24};
    private static final int COAST_LINE_COLOR = 0x4c6f78;
    private static final int BEACH = 0xeadcae;
    private static final int FOAM = 0xeef6f4;
    /** The direction of the fields, and their length and width in tiles and in units. */
    private static final double FIELD_COS = Math.cos(0.32);
    private static final double FIELD_SIN = Math.sin(0.32);

    private final BlockFrame frame;
    private final Palette palette;
    private final TerrainFields fields;
    private final DetailTexture texture;
    private final boolean vintage;
    private final double sharpness;
    private final double beachWidth;
    private final double[] coastLines;
    private final int wetSand;
    private final int marsh;
    private final int hedge;
    private final int mudColor;
    /** The distance of the place asked for last to the edge of its field, in units. */
    private double fieldEdge;

    /**
     * Prepares the colors.
     *
     * @param frame the block
     * @param palette the colors
     * @param fields the properties of the ground
     * @param texture the fine structures
     */
    Ground(BlockFrame frame, Palette palette, TerrainFields fields, DetailTexture texture) {
        this.frame = frame;
        this.palette = palette;
        this.fields = fields;
        this.texture = texture;
        vintage = palette.vintage();
        sharpness = Math.sqrt(frame.scale);
        beachWidth = 1 / Math.pow(frame.scale, 0.4);
        coastLines = frame.far ? FEWEST_COAST_LINES : frame.close ? COAST_LINES : FEWER_COAST_LINES;
        wetSand = Colors.mix(palette.bank(), 0xdccf9c, 0.6);
        marsh = vintage ? 0xdfe0bc : Colors.mix(0x8fa85c, palette.grass(), 0.35);
        hedge = Colors.scale(palette.jungle(), 1.05);
        mudColor = vintage ? 0xe2dcc0 : Colors.mix(0x9fc4a4, palette.shallowSea(), 0.35);
    }

    /**
     * Colors the block, without its margin.
     *
     * @param image an RGB image of the size of a block
     */
    void paint(BufferedImage image) {
        int[] pixels = ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
        int tileSize = frame.zoom.tileSize();
        int mapX = frame.left * tileSize;
        int mapY = frame.top * tileSize;
        double grain = palette.grain() * 2 * frame.scale;
        int out = 0;
        for (int row = 0; row < BlockFrame.SIZE; row++) {
            int y = row + frame.padding;
            int textureRow = (y + mapY & DetailTexture.SIZE - 1) * DetailTexture.SIZE;
            for (int column = 0; column < BlockFrame.SIZE; column++) {
                int x = column + frame.padding;
                int i = y * frame.width + x;
                int detail = textureRow + (x + mapX & DetailTexture.SIZE - 1);
                double seaShare = fields.content.sea()
                        ? Math.clamp((fields.sea[i] - 0.5) * 45 * frame.scale + 0.5, 0.0, 1.0) : 0;
                int color = seaShare < 1 ? land(i, x, y, detail) : 0;
                if (seaShare > 0) {
                    color = Colors.mix(color, sea(i, x, y, detail), seaShare);
                }
                if (vintage && fields.river[i] < 0.4) {
                    double distance = Math.abs(fields.sea[i] - 0.5) * tileSize;
                    if (distance < 1.4) {
                        color = Colors.mix(color, Palette.INK, (1 - Noise.step(0.5, 1.4, distance)) * 0.95);
                    }
                }
                double brightness = 1 + (Noise.at(x + mapX, y + mapY, 3) - 0.5) * grain
                        + (vintage ? fields.paper[i] : 0);
                pixels[out++] = Colors.scale(color, brightness);
            }
        }
    }

    /**
     * Returns the color of the land.
     *
     * @param i the pixel
     * @param x its column
     * @param y its row
     * @param detail its pixel in the texture
     * @return the color
     */
    private int land(int i, int x, int y, int detail) {
        double structure = texture.ground()[detail];
        int color = cover(i, x, y, structure);
        if (fields.content.high()) {
            color = highGround(color, i, structure);
        }
        double mud = fields.mud[i];
        double toSea = fields.toSea[i];
        if (mud > 0.01) {
            color = Colors.mix(color, marsh, mud * 0.75 * (1 - Noise.step(10, 60, toSea) * 0.5));
        }
        double river = fields.river[i];
        if (fields.bank[i] > 0.03 || river > 0.03) {
            color = river(color, i, detail);
        }
        if (!vintage && toSea < 14 * beachWidth) {
            double width = (6 + 5 * (structure - 0.3)) * beachWidth;
            color = Colors.mix(color, BEACH,
                    (1 - Noise.step(width * 0.4, width, toSea)) * (1 - Noise.step(0.1, 0.4, river)));
        }
        return color;
    }

    /**
     * Mixes the colors of clear land, jungle, desert, and farms.
     *
     * @param i the pixel
     * @param x its column
     * @param y its row
     * @param structure the fine structure of the ground
     * @return the color
     */
    private int cover(int i, int x, int y, double structure) {
        double clearShare = fields.clear[i];
        double jungleShare = fields.jungle[i];
        double desertShare = fields.desert[i];
        double farmShare = fields.farm[i];
        int clear = 0;
        int jungle = 0;
        int desert = 0;
        int farm = 0;
        if (clearShare > 0.004) {
            clear = Colors.scale(Colors.mix(palette.grass(), palette.dryGrass(),
                    Noise.step(0.3, 0.7, fields.variation[i]) * 0.75), 1 - (structure - 0.5) * 0.12);
        }
        if (jungleShare > 0.004) {
            jungle = Colors.scale(palette.jungle(), 1 + (structure - 0.5) * (vintage ? 0.06 : 0.3));
            if (!vintage) {
                jungle = Colors.mix(jungle, 0x2f5a2c, 0.12);
            }
        }
        if (desertShare > 0.004) {
            desert = palette.desert();
            if (!vintage) {
                double tileX = frame.tileX(x);
                double tileY = frame.tileY(y);
                double dunes = Math.sin((tileX * 1.1 + tileY * 2.3
                        + Noise.fractal(tileX * 1.2, tileY * 1.2, 4, 2) * 2.2) * (frame.far ? 5 : 9));
                desert = Colors.scale(desert, 1 + dunes * 0.045 + (structure - 0.5) * 0.08);
            }
        }
        if (farmShare > 0.004) {
            farm = farm(frame.tileX(x), frame.tileY(y));
        }
        if (clearShare > 0.996) {
            return clear;
        }
        if (jungleShare > 0.996) {
            return jungle;
        }
        if (farmShare > 0.996) {
            return farm;
        }
        int color = 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            double part = clearShare * (clear >> shift & 255) + jungleShare * (jungle >> shift & 255)
                    + desertShare * (desert >> shift & 255) + farmShare * (farm >> shift & 255);
            color |= (int) Math.min(255, part) << shift;
        }
        return color;
    }

    /**
     * Returns the color of a farm with its hedges.
     *
     * @param x the horizontal position in tiles
     * @param y the vertical position in tiles
     * @return the color
     */
    private int farm(double x, double y) {
        int color = field(x, y);
        if (frame.far) {
            color = Colors.mix(color, palette.fields()[0], 0.1);
        }
        double edge = fieldEdge * sharpness;
        if (vintage) {
            return edge < 0.8 ? Colors.mix(color, Palette.INK, frame.far ? 0.2 : 0.45) : color;
        }
        return Colors.mix(color, hedge, (1 - Noise.step(0.6, 2.2, edge)) * (frame.far ? 0.45 : 0.8));
    }

    /**
     * Returns the color of a field with its furrows and sets the distance to its edge.
     *
     * @param x the horizontal position in tiles
     * @param y the vertical position in tiles
     * @return the color
     */
    private int field(double x, double y) {
        double along = (x * FIELD_COS + y * FIELD_SIN) / 0.62;
        double across = (-x * FIELD_SIN + y * FIELD_COS) / 0.46;
        int row = (int) Math.floor(across);
        along += Noise.at(row, 0, 31) * 0.9;
        int column = (int) Math.floor(along);
        double a = along - column;
        double b = across - row;
        fieldEdge = Math.min(Math.min(a, 1 - a) * 29, Math.min(b, 1 - b) * 22);
        int color = palette.fields()[(int) (Noise.at(column, row, 32) * palette.fields().length * 0.999)];
        double furrow = Noise.at(column, row, 33) < 0.5 ? b * 22 : a * 29;
        if (vintage) {
            return furrow % 4.5 < 0.9 ? Colors.mix(color, Palette.INK, 0.22) : color;
        }
        return Colors.scale(color, 1 + 0.11 * Math.sin(furrow * Math.PI * 2 / 4));
    }

    /**
     * Adds the color and the light of hills and mountains.
     *
     * @param color the color of the ground
     * @param i the pixel
     * @param structure the fine structure of the ground
     * @return the color
     */
    private int highGround(int color, int i, double structure) {
        double hills = fields.hills[i];
        double foothills = fields.foothills[i];
        double mountains = fields.mountains[i];
        double contrast = structure - 0.5;
        if (hills > 0.004) {
            color = Colors.mix(color, Colors.scale(palette.hills(), 1 + contrast * 0.16), hills * 0.85);
        }
        if (foothills > 0.004) {
            color = Colors.mix(color, Colors.scale(palette.foothills(), 1 + contrast * 0.16), foothills * 0.94);
        }
        if (mountains > 0.004) {
            color = Colors.mix(color, Colors.scale(palette.mountains(), 1 + contrast * 0.12), mountains);
            double height = fields.height[i] + contrast * 8;
            double snow = vintage ? Noise.step(32, 35, height) * 0.75 : Noise.step(38.5, 42, height) * 0.92;
            color = Colors.mix(color, palette.snow(), snow * mountains);
        }
        float light = fields.light[i];
        return light == 0 ? color : Colors.scale(color, 1 + light * palette.relief());
    }

    /**
     * Adds a river and its banks.
     *
     * @param color the color of the ground
     * @param i the pixel
     * @param detail its pixel in the texture
     * @return the color
     */
    private int river(int color, int i, int detail) {
        double river = fields.river[i];
        double bank = fields.bank[i];
        double water;
        if (vintage) {
            color = Colors.mix(color, Palette.INK, Noise.step(0.12, 0.5, river) * (1 - Noise.step(0.5, 0.95, river)));
            water = Noise.step(0.55, 0.95, river);
        } else {
            color = Colors.mix(color, fields.mud[i] > 0.25 ? wetSand : palette.bank(),
                    Noise.step(0.05, 0.42, bank) * 0.75);
            water = Noise.step(0.3, 0.7, river);
        }
        if (water <= 0) {
            return color;
        }
        int waterColor = palette.river();
        if (!vintage) {
            waterColor = Colors.mix(Colors.mix(waterColor, palette.shallowSea(), 0.35), waterColor,
                    Noise.step(0.45, 0.9, bank));
        }
        double toSea = fields.toSea[i];
        if (toSea < 58) {
            // the river takes on the color of the sea
            waterColor = Colors.mix(waterColor, openSea(i, detail), 1 - Noise.step(0, 58, toSea));
        }
        return Colors.mix(color, waterColor, water);
    }

    /**
     * Returns the color of the sea with what follows the coast: foam, or the lines of an old map.
     *
     * @param i the pixel
     * @param x its column
     * @param y its row
     * @param detail its pixel in the texture
     * @return the color
     */
    private int sea(int i, int x, int y, int detail) {
        int color = openSea(i, detail);
        double toLand = fields.toLand[i];
        if (vintage) {
            if (toLand < 50) {
                double calm = (1 - 0.9 * Noise.step(0.05, 0.45, fields.mud[i]))
                        * (1 - Noise.step(0.05, 0.3, fields.river[i]));
                for (int line = 0; line < coastLines.length; line++) {
                    double share = 1 - Math.abs(toLand - coastLines[line]) * frame.scale / 0.75;
                    if (share > 0) {
                        color = Colors.mix(color, COAST_LINE_COLOR,
                                share * (0.62 - 0.52 * line / coastLines.length) * calm);
                    }
                }
            }
        } else if (toLand < 9) {
            double distance = Math.abs(toLand - 4 - 2 * Math.sin(frame.tileX(x) * 5 + frame.tileY(y) * 3));
            double width = 1.8 / sharpness;
            if (distance < width) {
                color = Colors.mix(color, FOAM, (1 - Noise.step(0.4, width, distance)) * 0.55
                        * Noise.step(0.3, 0.6, texture.ground()[detail] + 0.1)
                        * (1 - Noise.step(0.02, 0.2, fields.wideRiver[i]) * 0.8));
            }
        }
        return color;
    }

    /**
     * Returns the color of the water by the distance from the coast.
     *
     * @param i the pixel
     * @param detail its pixel in the texture
     * @return the color
     */
    private int openSea(int i, int detail) {
        double depth = vintage ? Noise.step(0, 46, fields.toLand[i]) * 0.6
                : Noise.step(0.42, 0.98, fields.wideSea[i] + (fields.variation[i] - 0.5) * 0.15);
        int color = Colors.mix(palette.shallowSea(), palette.deepSea(), depth);
        if (!vintage) {
            color = Colors.scale(color, 1 + texture.sea()[detail] + fields.swell[i]);
        }
        double mud = fields.mud[i];
        return mud > 0.01 ? Colors.mix(color, mudColor, mud * 0.6) : color;
    }
}
