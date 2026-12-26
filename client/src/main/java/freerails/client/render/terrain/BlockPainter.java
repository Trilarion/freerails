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
import freerails.model.map.TileTransition;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.geom.Line2D;
import java.awt.geom.QuadCurve2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferByte;
import java.util.ArrayList;
import java.util.List;

/**
 * Draws blocks of the map: first the ground, which takes most of the time and depends on the
 * terrain only, then what stands on it, where the track matters too. The result depends on nothing
 * but the terrain, the track, the zoom level, and the look. It reuses its memory and must not be
 * used by two threads at the same time.
 */
final class BlockPainter {

    private static final int TILE = BlockFrame.TILE;
    private static final TileTransition[] DIRECTIONS = TileTransition.getTransitions();

    private final Palette palette;
    private final PainterResources resources;
    private final Grids grids = new Grids();

    /**
     * The finished ground of a block.
     *
     * @param image the ground without the margin
     * @param trees the places of the trees
     */
    record GroundImage(BufferedImage image, Trees trees) {}

    /**
     * Creates a painter.
     *
     * @param style the look
     * @param resources what the painters of the look share
     */
    BlockPainter(TerrainStyle style, PainterResources resources) {
        palette = style.palette();
        this.resources = resources;
    }

    /**
     * Draws the ground of a block.
     *
     * @param terrain the terrain of the block
     * @param zoom the zoom level
     * @param x the first column of the block
     * @param y the first row of the block
     * @return the ground
     */
    GroundImage paintGround(TerrainSnapshot terrain, ZoomLevel zoom, int x, int y) {
        BlockFrame frame = new BlockFrame(zoom, x, y);
        grids.reset(frame.width);
        TerrainFields fields = new TerrainFields(terrain, frame, palette.vintage(), grids);
        BufferedImage image = new BufferedImage(BlockFrame.SIZE, BlockFrame.SIZE, BufferedImage.TYPE_INT_RGB);
        new Ground(frame, palette, fields, resources.texture(zoom)).paint(image);
        Graphics2D graphics = Pen.smooth(image.createGraphics());
        try {
            graphics.setTransform(frame.blockView());
            new GroundMarks(frame, fields, new Pen(graphics, palette), grids).draw(occupied(terrain, frame, false));
        } finally {
            graphics.dispose();
        }
        return new GroundImage(image, new Trees(frame, fields, palette.vintage()));
    }

    /**
     * Draws what stands on the ground: the bed of the track, trees, towns, and industries.
     *
     * @param ground the ground, which is not changed
     * @param terrain the terrain and the track of the block
     * @param zoom the zoom level
     * @param x the first column of the block
     * @param y the first row of the block
     * @return the finished block
     */
    BufferedImage paintObjects(GroundImage ground, TerrainSnapshot terrain, ZoomLevel zoom, int x, int y) {
        BlockFrame frame = new BlockFrame(zoom, x, y);
        BufferedImage image = new BufferedImage(BlockFrame.SIZE, BlockFrame.SIZE, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = Pen.smooth(image.createGraphics());
        try {
            graphics.drawImage(ground.image(), 0, 0, null);
            AffineTransform pixels = graphics.getTransform();
            graphics.setTransform(frame.blockView());
            graphics.setColor(palette.vintage() ? Colors.of(0xf6ecd2, 0.55) : Colors.of(0xd8ccaa, 0.42));
            drawTrackBed(graphics, terrain, frame, 15);
            graphics.setTransform(pixels);
            ground.trees().draw(graphics, resources.trees(zoom), occupied(terrain, frame, true));
            graphics.setTransform(frame.blockView());
            drawBuildings(new Pen(graphics, palette), terrain, frame);
        } finally {
            graphics.dispose();
        }
        return image;
    }

    /**
     * Draws the towns and industries.
     *
     * @param pen draws them, in units on the map
     * @param terrain the terrain
     * @param frame the block
     */
    private static void drawBuildings(Pen pen, TerrainSnapshot terrain, BlockFrame frame) {
        Towns towns = new Towns(terrain, frame, pen);
        Industries industries = new Industries(pen);
        IndustrySymbols symbols = new IndustrySymbols(pen);
        Waterfront waterfront = new Waterfront(terrain, pen);
        towns.drawCities();
        Graphics2D graphics = pen.graphics();
        for (int y = frame.top; y < frame.top + frame.tiles; y++) {
            for (int x = frame.left; x < frame.left + frame.tiles; x++) {
                TerrainKind kind = terrain.kindAt(x, y);
                if (!terrain.isOnMap(x, y) || !kind.isBuilt() || kind == TerrainKind.CITY) {
                    continue;
                }
                AffineTransform before = graphics.getTransform();
                graphics.translate((x + 0.5) * TILE, (y + 0.5) * TILE);
                if (frame.far) {
                    graphics.scale(1.15, 1.15);
                }
                int seed = x * 57 + y * 101;
                if (kind == TerrainKind.VILLAGE) {
                    towns.drawVillage(seed);
                } else if (kind == TerrainKind.HARBOR || kind == TerrainKind.LANDING) {
                    waterfront.draw(kind, x, y, frame.far);
                } else if (frame.far) {
                    symbols.draw(kind);
                } else {
                    industries.draw(kind, seed);
                }
                graphics.setTransform(before);
            }
        }
    }

    /**
     * Marks the pixels on which no trees and waves are drawn.
     *
     * @param terrain the terrain and the track
     * @param frame the block
     * @param withTrack whether track counts as well as buildings
     * @return whether each pixel, with the margin, is occupied
     */
    private static boolean[] occupied(TerrainSnapshot terrain, BlockFrame frame, boolean withTrack) {
        BufferedImage mask = new BufferedImage(frame.width, frame.width, BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D graphics = mask.createGraphics();
        try {
            graphics.setTransform(frame.paddedView());
            graphics.setColor(Color.WHITE);
            if (withTrack) {
                drawTrackBed(graphics, terrain, frame, 25 + frame.treeSize * 4);
            }
            for (int y = frame.top; y < frame.top + frame.tiles; y++) {
                for (int x = frame.left; x < frame.left + frame.tiles; x++) {
                    if (terrain.kindAt(x, y).isBuilt()) {
                        graphics.fillRect(x * TILE - 1, y * TILE - 1, TILE + 2, TILE + 2);
                    }
                }
            }
        } finally {
            graphics.dispose();
        }
        byte[] pixels = ((DataBufferByte) mask.getRaster().getDataBuffer()).getData();
        boolean[] occupied = new boolean[pixels.length];
        for (int i = 0; i < pixels.length; i++) {
            occupied[i] = pixels[i] != 0;
        }
        return occupied;
    }

    /**
     * Draws a band along the track in the current color.
     *
     * @param graphics draws in units on the map
     * @param terrain the track
     * @param frame the block
     * @param width the width of the band
     */
    private static void drawTrackBed(Graphics2D graphics, TerrainSnapshot terrain, BlockFrame frame, double width) {
        graphics.setStroke(new BasicStroke((float) width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        double half = TILE / 2.0;
        for (int y = frame.top; y < frame.top + frame.tiles; y++) {
            for (int x = frame.left; x < frame.left + frame.tiles; x++) {
                int track = terrain.trackAt(x, y);
                if (track == 0) {
                    continue;
                }
                double centerX = x * TILE + half;
                double centerY = y * TILE + half;
                List<TileTransition> ends = new ArrayList<>();
                for (TileTransition direction : DIRECTIONS) {
                    if ((track & direction.get8bitTemplate()) != 0) {
                        ends.add(direction);
                    }
                }
                if (ends.size() == 2) {
                    TileTransition from = ends.get(0);
                    TileTransition to = ends.get(1);
                    graphics.draw(new QuadCurve2D.Double(centerX + from.deltaX * half, centerY + from.deltaY * half,
                            centerX, centerY, centerX + to.deltaX * half, centerY + to.deltaY * half));
                } else {
                    for (TileTransition end : ends) {
                        graphics.draw(new Line2D.Double(centerX, centerY,
                                centerX + end.deltaX * half, centerY + end.deltaY * half));
                    }
                }
            }
        }
    }
}
