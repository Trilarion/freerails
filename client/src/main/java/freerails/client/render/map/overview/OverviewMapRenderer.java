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

/*
 * This program is free software; you can redistribute it and/or modify it under
 * the terms of the GNU General Public License as published by the Free Software
 * Foundation; either version 2 of the License, or (at your option) any later
 * version.
 *
 * This program is distributed in the hope that it will be useful, but WITHOUT
 * ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS
 * FOR A PARTICULAR PURPOSE. See the GNU General Public License for more
 * details.
 *
 * You should have received a copy of the GNU General Public License along with
 * this program; if not, write to the Free Software Foundation, Inc., 59 Temple
 * Place - Suite 330, Boston, MA 02111-1307, USA.
 */
package freerails.client.render.map.overview;

import freerails.client.render.map.MapRenderer;
import freerails.model.map.TileTransition;
import freerails.model.terrain.Terrain;
import freerails.model.terrain.TerrainCategory;
import freerails.model.track.TrackPiece;
import freerails.model.world.TerrainTile;
import freerails.model.world.UnmodifiableWorld;
import freerails.util.color.ARGBColor;
import freerails.util.geometry.IntPoint2D;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.QuadCurve2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Draws the overview map like a small atlas map: the terrain colors blend softly into each other,
 * hills and mountains are shaded as if lit from the north-west, the coasts are smooth with a
 * rim of shallow water, and rivers and track are lines. With enough pixels per tile it also
 * draws stations, cities, villages, and markers for industries and resources.
 * <p>
 * The image is drawn at its final size, so it stays sharp. A changed tile redraws only the part
 * of the image around it.
 */
public class OverviewMapRenderer implements MapRenderer {

    /**
     * The space for the overview map at the top of the side panel, in pixels: the panel's inner
     * width and a fixed height. The overview fills it horizontally or vertically.
     */
    public static final IntPoint2D SPACE = new IntPoint2D(484, 280);

    /** The pixels per tile from which stations, cities, and villages are drawn. */
    private static final double DETAIL_SCALE = 2;
    /** The pixels per tile from which industries and resources get markers. */
    private static final double MARKER_SCALE = 3;
    /** The tiles around a changed tile that are drawn again, for the smoothing. */
    private static final int MARGIN = 2;
    private static final int DEEP_SEA = 0x4f7fb0;
    private static final int SHALLOW_SEA = 0x9cc3e0;
    private static final Color TRACK = new Color(0x2b2b2b);
    private static final Color STATION = Color.WHITE;
    private static final Color OUTLINE = new Color(0x222222);
    /** The direction to the light, from the north-west and above, normalized. */
    private static final double[] LIGHT = normalize(-1, -1, 1.6);
    /** How strongly slopes are shaded. */
    private static final double RELIEF = 0.9;

    private final UnmodifiableWorld world;
    private final IntPoint2D mapSize;
    private final IntPoint2D imageSize;
    private final double scale;
    private final Map<Integer, ARGBColor> terrainColors;
    private final Map<Integer, Kind> kinds = new HashMap<>();
    private final Map<Integer, Float> heights = new HashMap<>();
    private final int plainColor;
    private final Color riverColor;
    private final BufferedImage image;
    /** Per tile: the color of the land, its height, and whether it is sea (1) or not (0). */
    private final int[] landColor;
    private final float[] height;
    private final float[] water;
    /** The tiles to draw again before the next paint, or {@code null} if none. */
    private Rectangle dirty;

    /**
     * What a terrain type is drawn as.
     */
    private enum Kind { SEA, RIVER, LAND, CITY, VILLAGE, MARKER }

    /**
     * Creates an overview renderer and draws the whole map.
     *
     * @param world the world
     * @param imageSize the image size
     * @param terrainColors the overview color of every terrain type, keyed by terrain ID
     */
    private OverviewMapRenderer(UnmodifiableWorld world, IntPoint2D imageSize, Map<Integer, ARGBColor> terrainColors) {
        this.world = world;
        mapSize = world.getMapSize();
        this.imageSize = imageSize;
        this.terrainColors = terrainColors;
        scale = (double) imageSize.y() / mapSize.y();
        Integer plain = null;
        Integer river = null;
        for (Terrain terrain : world.getTerrains()) {
            kinds.put(terrain.getId(), kind(terrain));
            heights.put(terrain.getId(), height(terrain));
            if (terrain.getCategory() == TerrainCategory.COUNTRY && (plain == null || terrain.getName().equals("Clear"))) {
                plain = color(terrain.getId());
            }
            if (terrain.getCategory() == TerrainCategory.RIVER && river == null) {
                river = color(terrain.getId());
            }
        }
        plainColor = plain == null ? 0xa3c585 : plain;
        riverColor = new Color(river == null ? 0x3f78b5 : river);
        image = new BufferedImage(Math.max(1, imageSize.x()), Math.max(1, imageSize.y()), BufferedImage.TYPE_INT_RGB);
        int tiles = mapSize.x() * mapSize.y();
        landColor = new int[tiles];
        height = new float[tiles];
        water = new float[tiles];
        refreshAll();
    }

    /**
     * Creates an overview of the whole map that fits into a size, keeping the map's aspect ratio.
     *
     * @param world the game world being queried
     * @param maxSize the largest width (x) and height (y) of the overview, in pixels
     * @param terrainColors the overview color of every terrain type, keyed by terrain ID
     * @return the overview renderer
     */
    public static MapRenderer create(UnmodifiableWorld world, IntPoint2D maxSize, Map<Integer, ARGBColor> terrainColors) {
        // Work with doubles to avoid rounding errors.
        IntPoint2D mapSize = world.getMapSize();
        double worldWidth = mapSize.x();
        double worldHeight = mapSize.y();
        double scale;

        if (worldWidth / worldHeight > (double) maxSize.x() / maxSize.y()) {
            scale = maxSize.x() / worldWidth;
        } else {
            scale = maxSize.y() / worldHeight;
        }

        double height = scale * worldHeight;
        double width = scale * worldWidth;

        return new OverviewMapRenderer(world, new IntPoint2D((int) width, (int) height), terrainColors);
    }

    /**
     * Returns the size of a tile in pixels.
     *
     * @return the scale
     */
    @Override
    public float scale() {
        return (float) scale;
    }

    /**
     * Paints the whole overview image; the overview has no dynamic overlays.
     *
     * @param g the graphics to paint on
     * @param visibleRect ignored: the whole image is painted
     */
    @Override
    public void paintBackgroundRect(Graphics g, Rectangle visibleRect) {
        if (dirty != null) {
            draw(dirty);
            dirty = null;
        }
        g.drawImage(image, 0, 0, null);
    }

    /**
     * Draws the part of the image around a tile again before the next paint.
     *
     * @param tileLocation the changed tile
     */
    @Override
    public void refreshTile(IntPoint2D tileLocation) {
        update(tileLocation.x(), tileLocation.y());
        markDirty(new Rectangle(tileLocation.x(), tileLocation.y(), 1, 1));
    }

    /**
     * Returns the map size in pixels.
     *
     * @return the map size in pixels produced by this method
     */
    @Override
    public IntPoint2D getMapSizeInPixels() {
        return imageSize;
    }

    /**
     * Draws the whole image again before the next paint.
     */
    @Override
    public void refreshAll() {
        for (int x = 0; x < mapSize.x(); x++) {
            for (int y = 0; y < mapSize.y(); y++) {
                update(x, y);
            }
        }
        markDirty(new Rectangle(0, 0, mapSize.x(), mapSize.y()));
    }

    /**
     * Adds tiles to those to draw again.
     *
     * @param tiles the tiles
     */
    private void markDirty(Rectangle tiles) {
        dirty = dirty == null ? tiles : dirty.union(tiles);
    }

    /**
     * Reads the land color, height, and water of a tile from the world.
     *
     * @param x the column
     * @param y the row
     */
    private void update(int x, int y) {
        int terrainId = world.getTile(new IntPoint2D(x, y)).terrainTypeId();
        Kind kind = kinds.getOrDefault(terrainId, Kind.LAND);
        int index = y * mapSize.x() + x;
        landColor[index] = switch (kind) {
            case LAND -> color(terrainId);
            // Without room for blocks and dots, cities and villages color their tiles.
            case CITY, VILLAGE -> scale < DETAIL_SCALE ? color(terrainId) : plainColor;
            default -> plainColor;
        };
        height[index] = heights.getOrDefault(terrainId, 1f);
        water[index] = kind == Kind.SEA ? 1 : 0;
    }

    /**
     * Draws the image around some tiles: first the terrain pixel by pixel, then the lines and
     * symbols on top.
     *
     * @param tiles the tiles
     */
    private void draw(Rectangle tiles) {
        Rectangle area = new Rectangle(tiles.x - MARGIN, tiles.y - MARGIN, tiles.width + 2 * MARGIN,
                tiles.height + 2 * MARGIN).intersection(new Rectangle(0, 0, mapSize.x(), mapSize.y()));
        int left = Math.max(0, (int) Math.floor(area.x * scale));
        int top = Math.max(0, (int) Math.floor(area.y * scale));
        int right = Math.min(image.getWidth(), (int) Math.ceil((area.x + area.width) * scale));
        int bottom = Math.min(image.getHeight(), (int) Math.ceil((area.y + area.height) * scale));
        if (right <= left || bottom <= top) {
            return;
        }
        drawTerrain(left, top, right, bottom);

        Graphics2D g = image.createGraphics();
        try {
            g.setClip(left, top, right - left, bottom - top);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            int x0 = Math.max(0, area.x - 1);
            int y0 = Math.max(0, area.y - 1);
            int x1 = Math.min(mapSize.x(), area.x + area.width + 1);
            int y1 = Math.min(mapSize.y(), area.y + area.height + 1);
            drawRivers(g, x0, y0, x1, y1);
            if (scale >= DETAIL_SCALE) {
                drawSettlements(g, x0, y0, x1, y1);
            }
            drawTrack(g, x0, y0, x1, y1);
        } finally {
            g.dispose();
        }
    }

    /**
     * Draws the land, its relief, and the sea, pixel by pixel.
     *
     * @param left the first column of pixels
     * @param top the first row of pixels
     * @param right the column after the last
     * @param bottom the row after the last
     */
    private void drawTerrain(int left, int top, int right, int bottom) {
        int width = right - left;
        int height = bottom - top;
        // The heights include a border of one pixel, for the slopes.
        float[] heightField = new float[(width + 2) * (height + 2)];
        for (int py = 0; py < height + 2; py++) {
            for (int px = 0; px < width + 2; px++) {
                heightField[py * (width + 2) + px] = (float) sample(this.height, left + px - 1, top + py - 1);
            }
        }
        double flat = LIGHT[2];
        double coastSharpness = Math.max(scale, 1.5);
        int[] pixels = new int[width * height];
        for (int py = 0; py < height; py++) {
            for (int px = 0; px < width; px++) {
                int x = left + px;
                int y = top + py;
                int center = (py + 1) * (width + 2) + px + 1;
                // The slope in height per tile, and the light that falls on it.
                double slopeX = (heightField[center + 1] - heightField[center - 1]) / 2 * scale;
                double slopeY = (heightField[center + width + 2] - heightField[center - width - 2]) / 2 * scale;
                double[] normal = normalize(-slopeX * RELIEF, -slopeY * RELIEF, 1);
                double light = normal[0] * LIGHT[0] + normal[1] * LIGHT[1] + normal[2] * LIGHT[2];
                int land = shade(land(x, y), 1 + 1.6 * (light - flat));

                double sea = sample(water, x, y);
                double seaAlpha = clamp((sea - 0.5) * coastSharpness + 0.5);
                int seaColor = mix(SHALLOW_SEA, DEEP_SEA, clamp((sea - 0.5) / 0.4));
                pixels[py * width + px] = mix(land, seaColor, seaAlpha);
            }
        }
        image.setRGB(left, top, width, height, pixels, 0, width);
    }

    /**
     * Returns the land color at a pixel: the colors of the nearby land tiles, blended softly like
     * paint, so that single tiles of farm or desert become patches rather than squares.
     *
     * @param x the column of the pixel
     * @param y the row of the pixel
     * @return the color
     */
    private int land(int x, int y) {
        double u = (x + 0.5) / scale - 0.5;
        double v = (y + 0.5) / scale - 0.5;
        int column = (int) Math.floor(u);
        int row = (int) Math.floor(v);
        double[] wx = bSpline(u - column);
        double[] wy = bSpline(v - row);
        double r = 0;
        double g = 0;
        double b = 0;
        double total = 0;
        for (int dy = 0; dy < 4; dy++) {
            for (int dx = 0; dx < 4; dx++) {
                int index = index(column - 1 + dx, row - 1 + dy);
                double weight = wx[dx] * wy[dy];
                // The sea is not land, so it does not darken the land at the coast.
                weight *= 1 - water[index] * 0.999;
                int color = landColor[index];
                r += weight * (color >> 16 & 0xff);
                g += weight * (color >> 8 & 0xff);
                b += weight * (color & 0xff);
                total += weight;
            }
        }
        return rgb(r / total, g / total, b / total);
    }

    /**
     * Returns a value of the tiles at a pixel as a smooth surface over the tiles (a cubic
     * B-spline), so that coasts and hills have no corners.
     *
     * @param values the value of every tile
     * @param x the column of the pixel
     * @param y the row of the pixel
     * @return the value
     */
    private double sample(float[] values, int x, int y) {
        double u = (x + 0.5) / scale - 0.5;
        double v = (y + 0.5) / scale - 0.5;
        int column = (int) Math.floor(u);
        int row = (int) Math.floor(v);
        double[] wx = bSpline(u - column);
        double[] wy = bSpline(v - row);
        double sum = 0;
        for (int j = 0; j < 4; j++) {
            double rowSum = 0;
            for (int i = 0; i < 4; i++) {
                rowSum += wx[i] * values[index(column - 1 + i, row - 1 + j)];
            }
            sum += wy[j] * rowSum;
        }
        return sum;
    }

    /**
     * Returns the weights of the cubic B-spline for the four tiles around a position.
     *
     * @param t the position between the second and the third tile, from 0 to 1
     * @return the weights
     */
    private static double[] bSpline(double t) {
        double s = 1 - t;
        return new double[] {s * s * s / 6, (3 * t * t * t - 6 * t * t + 4) / 6,
                (-3 * t * t * t + 3 * t * t + 3 * t + 1) / 6, t * t * t / 6};
    }

    /**
     * Draws the rivers as smooth lines through their tiles and into the sea.
     *
     * @param g the graphics
     * @param x0 the first column of tiles
     * @param y0 the first row of tiles
     * @param x1 the column after the last
     * @param y1 the row after the last
     */
    private void drawRivers(Graphics2D g, int x0, int y0, int x1, int y1) {
        g.setColor(riverColor);
        g.setStroke(new BasicStroke((float) Math.max(0.9, scale * 0.3), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int x = x0; x < x1; x++) {
            for (int y = y0; y < y1; y++) {
                if (kindAt(x, y) != Kind.RIVER) {
                    continue;
                }
                List<double[]> ends = new ArrayList<>();
                for (TileTransition step : TileTransition.getTransitions()) {
                    int dx = step.deltaX;
                    int dy = step.deltaY;
                    Kind next = kindAt(x + dx, y + dy);
                    boolean diagonal = dx != 0 && dy != 0;
                    if (!diagonal && next == Kind.SEA) {
                        ends.add(new double[] {dx * 0.6, dy * 0.6});
                    } else if (next == Kind.RIVER && (!diagonal
                            // A diagonal step, where the river does not go round a corner.
                            || kindAt(x + dx, y) != Kind.RIVER && kindAt(x, y + dy) != Kind.RIVER)) {
                        ends.add(new double[] {dx * 0.5, dy * 0.5});
                    }
                }
                drawHalves(g, x, y, ends);
            }
        }
    }

    /**
     * Draws cities as blocks, villages as dots, and, with enough room, industries and resources
     * as small markers.
     *
     * @param g the graphics
     * @param x0 the first column of tiles
     * @param y0 the first row of tiles
     * @param x1 the column after the last
     * @param y1 the row after the last
     */
    private void drawSettlements(Graphics2D g, int x0, int y0, int x1, int y1) {
        for (int x = x0; x < x1; x++) {
            for (int y = y0; y < y1; y++) {
                int terrainId = world.getTile(new IntPoint2D(x, y)).terrainTypeId();
                Kind kind = kinds.getOrDefault(terrainId, Kind.LAND);
                g.setColor(new Color(color(terrainId)));
                if (kind == Kind.CITY) {
                    // Blocks of neighbouring city tiles touch, so a city reads as one place.
                    double inset = scale * 0.06;
                    g.fill(new Rectangle2D.Double(x * scale + inset, y * scale + inset, scale - 2 * inset,
                            scale - 2 * inset));
                } else if (kind == Kind.VILLAGE) {
                    double size = scale * 0.6;
                    g.fill(new Ellipse2D.Double((x + 0.5) * scale - size / 2, (y + 0.5) * scale - size / 2, size, size));
                } else if (kind == Kind.MARKER && scale >= MARKER_SCALE) {
                    double size = Math.max(2, scale * 0.4);
                    g.fill(new Rectangle2D.Double((x + 0.5) * scale - size / 2, (y + 0.5) * scale - size / 2, size,
                            size));
                }
            }
        }
    }

    /**
     * Draws the track as lines between the tile centers, and, with enough room, stations as
     * white squares.
     *
     * @param g the graphics
     * @param x0 the first column of tiles
     * @param y0 the first row of tiles
     * @param x1 the column after the last
     * @param y1 the row after the last
     */
    private void drawTrack(Graphics2D g, int x0, int y0, int x1, int y1) {
        float width = (float) Math.max(1.2, scale * 0.38);
        BasicStroke single = new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
        BasicStroke doubled = new BasicStroke(width * 1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
        g.setColor(TRACK);
        for (int x = x0; x < x1; x++) {
            for (int y = y0; y < y1; y++) {
                TrackPiece piece = world.getTile(new IntPoint2D(x, y)).trackPiece();
                if (piece == null) {
                    continue;
                }
                g.setStroke(piece.trackType().isDouble() ? doubled : single);
                List<double[]> ends = new ArrayList<>();
                for (TileTransition transition : TileTransition.getTransitions()) {
                    if (piece.trackConfiguration().contains(transition)) {
                        ends.add(new double[] {transition.deltaX * 0.5, transition.deltaY * 0.5});
                    }
                }
                drawHalves(g, x, y, ends);
            }
        }
        if (scale < DETAIL_SCALE) {
            return;
        }
        double size = Math.max(3, scale * 0.8);
        g.setStroke(new BasicStroke(1));
        for (int x = x0; x < x1; x++) {
            for (int y = y0; y < y1; y++) {
                TrackPiece piece = world.getTile(new IntPoint2D(x, y)).trackPiece();
                if (piece != null && piece.trackType().isStation()) {
                    Rectangle2D square = new Rectangle2D.Double((x + 0.5) * scale - size / 2,
                            (y + 0.5) * scale - size / 2, size, size);
                    g.setColor(STATION);
                    g.fill(square);
                    g.setColor(OUTLINE);
                    g.draw(square);
                }
            }
        }
    }

    /**
     * Draws the part of a line of tiles, a river or track, that lies in one tile: from the tile's
     * center towards each neighbour it connects to, ending halfway, where the neighbour goes on.
     * A tile with two connections gets a curve, so that a line of tiles that steps sideways
     * becomes a smooth bend instead of a staircase.
     *
     * @param g the graphics
     * @param x the column of the tile
     * @param y the row of the tile
     * @param ends the ends of the connections, relative to the tile's center, in tiles
     */
    private void drawHalves(Graphics2D g, int x, int y, List<double[]> ends) {
        double centerX = (x + 0.5) * scale;
        double centerY = (y + 0.5) * scale;
        if (ends.size() == 2) {
            double[] a = ends.get(0);
            double[] b = ends.get(1);
            g.draw(new QuadCurve2D.Double(centerX + a[0] * scale, centerY + a[1] * scale, centerX, centerY,
                    centerX + b[0] * scale, centerY + b[1] * scale));
        } else if (ends.isEmpty()) {
            g.draw(new Line2D.Double(centerX, centerY, centerX, centerY));
        } else {
            for (double[] end : ends) {
                g.draw(new Line2D.Double(centerX, centerY, centerX + end[0] * scale, centerY + end[1] * scale));
            }
        }
    }

    /**
     * Returns what the tile at a position is drawn as; outside the map, land.
     *
     * @param x the column
     * @param y the row
     * @return the kind
     */
    private Kind kindAt(int x, int y) {
        if (x < 0 || y < 0 || x >= mapSize.x() || y >= mapSize.y()) {
            return Kind.LAND;
        }
        return kinds.getOrDefault(world.getTile(new IntPoint2D(x, y)).terrainTypeId(), Kind.LAND);
    }

    /**
     * Returns the index of a tile, with positions outside the map moved to its edge.
     *
     * @param x the column
     * @param y the row
     * @return the index
     */
    private int index(int x, int y) {
        int column = Math.clamp(x, 0, mapSize.x() - 1);
        int row = Math.clamp(y, 0, mapSize.y() - 1);
        return row * mapSize.x() + column;
    }

    /**
     * Returns the overview color of a terrain type, without alpha.
     *
     * @param terrainId the terrain type
     * @return the color
     */
    private int color(int terrainId) {
        ARGBColor color = terrainColors.get(terrainId);
        return color == null ? 0xff00ff : color.getARGB() & 0xffffff;
    }

    /**
     * Returns what a terrain type is drawn as.
     *
     * @param terrain the terrain type
     * @return the kind
     */
    private static Kind kind(Terrain terrain) {
        return switch (terrain.getCategory()) {
            case OCEAN -> Kind.SEA;
            case RIVER -> Kind.RIVER;
            case URBAN -> terrain.getName().equals("Village") ? Kind.VILLAGE : Kind.CITY;
            case INDUSTRY, RESOURCE -> Kind.MARKER;
            case HILL, COUNTRY, SPECIAL -> Kind.LAND;
        };
    }

    /**
     * Returns the height of a terrain type for the shading, in tiles. The terrain types have no
     * heights, so they follow from the names of the hill types.
     *
     * @param terrain the terrain type
     * @return the height
     */
    private static float height(Terrain terrain) {
        return switch (terrain.getCategory()) {
            case OCEAN -> 0f;
            case RIVER -> 1f;
            case HILL -> switch (terrain.getName()) {
                case "Foothills" -> 1.5f;
                case "Mountain" -> 3.2f;
                default -> 2.2f;
            };
            default -> 1f;
        };
    }

    /**
     * Makes a color lighter (factor above 1, towards white) or darker (below 1).
     *
     * @param color the color
     * @param factor the factor
     * @return the shaded color
     */
    private static int shade(int color, double factor) {
        double f = Math.clamp(factor, 0.55, 1.45);
        if (f < 1) {
            return rgb((color >> 16 & 0xff) * f, (color >> 8 & 0xff) * f, (color & 0xff) * f);
        }
        return mix(color, 0xffffff, (f - 1) * 0.9);
    }

    /**
     * Mixes two colors.
     *
     * @param a the first color
     * @param b the second color
     * @param t the share of the second color, from 0 to 1
     * @return the mixed color
     */
    private static int mix(int a, int b, double t) {
        return rgb((a >> 16 & 0xff) * (1 - t) + (b >> 16 & 0xff) * t, (a >> 8 & 0xff) * (1 - t) + (b >> 8 & 0xff) * t,
                (a & 0xff) * (1 - t) + (b & 0xff) * t);
    }

    /**
     * Returns a color from its components.
     *
     * @param r the red component, from 0 to 255
     * @param g the green component
     * @param b the blue component
     * @return the color
     */
    private static int rgb(double r, double g, double b) {
        return (int) Math.round(Math.clamp(r, 0, 255)) << 16 | (int) Math.round(Math.clamp(g, 0, 255)) << 8
                | (int) Math.round(Math.clamp(b, 0, 255));
    }

    /**
     * Limits a value to the range from 0 to 1.
     *
     * @param value the value
     * @return the limited value
     */
    private static double clamp(double value) {
        return Math.clamp(value, 0, 1);
    }

    /**
     * Returns a vector of length 1.
     *
     * @param x the x component
     * @param y the y component
     * @param z the z component
     * @return the normalized vector
     */
    private static double[] normalize(double x, double y, double z) {
        double length = Math.sqrt(x * x + y * y + z * z);
        return new double[] {x / length, y / length, z / length};
    }
}
