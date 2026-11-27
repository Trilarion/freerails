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

package freerails;

import freerails.model.track.TrackConfiguration;
import freerails.model.terrain.TileTransition;

import java.awt.*;
import java.awt.geom.*;
import java.awt.geom.CubicCurve2D.Double;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Provides methods that render track pieces.
 *
 * @see freerails.TrackTilesGenerator
 */
class TrackRenderer {

    private static final double sleeperLength = 6;
    private static final float sleeperWidth = 2.0f;
    private static final float targetSleeperGap = 2.5f;
    /**
     * Tile edge length in pixels the track is drawn for. A track piece is
     * drawn centered in an area twice this size, so curves and icons can
     * reach into the neighboring tiles.
     */
    static final float TILE_SIZE = 30.0f;
    private static final float gauge = 3.0f;
    private static final float doubleTrackGap = 4.0f;
    /**
     * Width of the ballast bed, just wider than the sleepers.
     */
    private static final float ballastWidth = 6.8f;
    private static final Color SLEEPERS_COLOR = new Color(106, 58, 38);
    /**
     * Base color of the rails; a lighter highlight is drawn along their middle.
     */
    private static final Color RAILS_COLOR = new Color(108, 108, 112);
    /**
     * A faint, translucent ballast that only tints the ground under the track.
     */
    private static final Color BALLAST_COLOR = new Color(90, 84, 76, 56);
    /**
     * Tunnels: a faint dark band with dashed dark rails, track running underground.
     */
    private static final Color TUNNEL_BAND_COLOR = new Color(0, 0, 0, 48);
    private static final Color TUNNEL_RAILS_COLOR = new Color(40, 40, 44);
    private static final float tunnelBandWidth = 5.0f;
    private static final float tunnelDash = 2.2f;
    private static final float tunnelGap = 1.6f;
    /**
     * Ferry routes: a light, translucent dashed lane on the water.
     */
    private static final Color FERRY_LANE_COLOR = new Color(255, 255, 255, 170);
    private static final float ferryDash = 3.0f;
    private static final float ferryGap = 2.5f;
    private static final float ferryLaneWidth = 1.1f;

    /**
     * How a track piece is drawn.
     */
    enum Style {
        /** Ballast, sleepers and rails. */
        TRACK,
        /** Dashed rails over a faint dark band, without sleepers. */
        TUNNEL,
        /** A dashed lane on the water instead of track. */
        FERRY
    }

    private final Stroke rail = new BasicStroke(1.0f);
    private final Stroke railHighlight = new BasicStroke(0.45f);
    boolean doubleTrack = false;
    Style style = Style.TRACK;

    /**
     * Creates a parallel line offset from the supplied line.
     *
     * @param line the source line
     * @param shift the perpendicular offset
     * @return the parallel line
     */
    private static Line2D.Double createParallelLine(Line2D.Double line, double shift) {
        Line2D.Double returnValue = new Line2D.Double(line.getP1(), line.getP2());
        double distance = line.getP1().distance(line.getP2());
        double dRatio = shift / distance;
        double dx = (line.x1 - line.x2) * dRatio;
        double dy = (line.y1 - line.y2) * dRatio;
        returnValue.x1 -= dy;
        returnValue.y1 += dx;
        returnValue.x2 -= dy;
        returnValue.y2 += dx;
        return returnValue;
    }

    /**
     * Creates an adjacent curve by offsetting each end of the source curve.
     *
     * @param c the source curve
     * @param shift1 the offset at the first end
     * @param shift2 the offset at the second end
     * @return the adjacent curve
     */
    private static CubicCurve2D.Double createAdjacentCurve(CubicCurve2D.Double c, double shift1, double shift2) {
        Line2D.Double line1 = new Line2D.Double(c.getX1(), c.getY1(), c.getCtrlX1(), c.getCtrlY1());
        Line2D.Double line2 = new Line2D.Double(c.getX2(), c.getY2(), c.getCtrlX2(), c.getCtrlY2());
        line1 = createParallelLine(line1, shift1);
        line2 = createParallelLine(line2, -shift2);
        return new CubicCurve2D.Double(line1.x1, line1.y1, line1.x2, line1.y2, line2.x2, line2.y2, line2.x1, line2.y1);
    }

    /**
     * Returns the length of a curve.
     *
     * @param curve the curve to measure
     * @return the length of its flattened path
     */
    private static double length(Shape curve) {
        PathIterator fpt = curve.getPathIterator(new AffineTransform(), 0.01);
        double length = 0;
        double[] coords = new double[6];
        fpt.currentSegment(coords);
        double lastX = coords[0];
        double lastY = coords[1];
        for (; !fpt.isDone(); fpt.next()) {
            fpt.currentSegment(coords);
            length += Math.hypot(coords[0] - lastX, coords[1] - lastY);
            lastX = coords[0];
            lastY = coords[1];
        }
        return length;
    }

    /**
     * Creates a dashed stroke whose pattern fits a whole number of times into
     * the curve and starts and ends with half a gap, so the pattern continues
     * without a seam into the neighboring tile.
     *
     * @param curve the curve the stroke is used for
     * @param width the stroke width
     * @param dash the length of a dash
     * @param targetGap the preferred gap between dashes
     * @return the dashed stroke
     */
    private static BasicStroke fittedDashes(Shape curve, float width, float dash, float targetGap) {
        double length = length(curve);
        int count = Math.max(1, (int) (length / (dash + targetGap)));
        float gap = (float) length / count - dash;
        float[] pattern = {dash, gap};
        return new BasicStroke(width, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10.0f, pattern, dash + gap / 2);
    }

    /**
     * Paints all track sections represented by a track configuration.
     * Opposite directions are joined by straight sections; every other
     * direction is joined by a curve to the direction farthest from it, or
     * ends in the center if no direction is at least 90 degrees away. So a
     * four-way crossing shows two straights instead of every possible curve.
     *
     * @param g2 the graphics context used for painting
     * @param conf the track configuration to render
     */
    void paintTrackConf(Graphics2D g2, TrackConfiguration conf) {
        List<TileTransition> present = new ArrayList<>();
        for (TileTransition direction : TileTransition.getTransitions()) {
            if (conf.contains(direction)) {
                present.add(direction);
            }
        }

        Collection<Double> sections = new ArrayList<>();
        Set<TileTransition> joined = new HashSet<>();
        for (TileTransition direction : present) {
            TileTransition opposite = direction.getOpposite();
            if (!joined.contains(direction) && present.contains(opposite)) {
                addSection(sections, toCurve(direction, opposite));
                joined.add(direction);
                joined.add(opposite);
            }
        }

        Set<Set<TileTransition>> curves = new HashSet<>();
        for (TileTransition branch : present) {
            if (joined.contains(branch)) {
                continue;
            }
            TileTransition farthest = null;
            for (TileTransition other : present) {
                if (other != branch && cosine(branch, other) <= 0
                        && (farthest == null || cosine(branch, other) < cosine(branch, farthest))) {
                    farthest = other;
                }
            }
            if (farthest == null) {
                addSection(sections, toCurve(branch));
            } else if (curves.add(Set.of(branch, farthest))) {
                addSection(sections, toCurve(branch, farthest));
            }
        }
        paintTrack(g2, sections);
    }

    /**
     * Adds a track section, or two parallel ones for double track.
     *
     * @param sections the sections to add to
     * @param section the center line of the section
     */
    private void addSection(Collection<Double> sections, Double section) {
        if (doubleTrack) {
            sections.add(createAdjacentCurve(section, doubleTrackGap, doubleTrackGap));
            sections.add(createAdjacentCurve(section, -doubleTrackGap, -doubleTrackGap));
        } else {
            sections.add(section);
        }
    }

    /**
     * Returns the cosine of the angle between two directions: 1 for the same
     * direction, 0 for a right angle and -1 for opposite directions.
     *
     * @param a the first direction
     * @param b the second direction
     * @return the cosine of the angle between them
     */
    private static double cosine(TileTransition a, TileTransition b) {
        return (a.deltaX * b.deltaX + a.deltaY * b.deltaY)
                / (Math.hypot(a.deltaX, a.deltaY) * Math.hypot(b.deltaX, b.deltaY));
    }

    /**
     * Creates a curve connecting a tile edge to its center.
     *
     * @param a the transition at the tile edge
     * @return the curve for that transition
     */
    private CubicCurve2D.Double toCurve(TileTransition a) {
        float halfTile = TILE_SIZE / 2;
        Point2D.Double start, end, one;
        start = new Point2D.Double();
        start.x = TILE_SIZE + halfTile * a.deltaX;
        start.y = TILE_SIZE + halfTile * a.deltaY;
        one = controlPoint(start);
        end = new Point2D.Double(TILE_SIZE, TILE_SIZE);
        CubicCurve2D.Double returnValue = new CubicCurve2D.Double();
        returnValue.setCurve(start, one, one, end);
        return returnValue;
    }

    /**
     * Creates a curve connecting two tile edges.
     *
     * @param a the transition at the first edge
     * @param b the transition at the second edge
     * @return the curve connecting the transitions
     */
    private CubicCurve2D.Double toCurve(TileTransition a, TileTransition b) {
        float halfTile = TILE_SIZE / 2;
        Point2D.Double start, end, one, two;
        start = new Point2D.Double();
        start.x = TILE_SIZE + halfTile * a.deltaX;
        start.y = TILE_SIZE + halfTile * a.deltaY;
        one = controlPoint(start);
        end = new Point2D.Double();
        end.x = TILE_SIZE + halfTile * b.deltaX;
        end.y = TILE_SIZE + halfTile * b.deltaY;
        two = controlPoint(end);
        CubicCurve2D.Double returnValue = new CubicCurve2D.Double();
        returnValue.setCurve(start, one, two, end);
        return returnValue;
    }

    /**
     * Paints the supplied track sections in the current style. Each layer is
     * drawn for all sections before the next, so crossing sections do not
     * cover each other's rails.
     *
     * @param g the graphics context used for painting
     * @param sections the track sections to render
     */
    private void paintTrack(Graphics2D g, Collection<Double> sections) {

        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);

        switch (style) {
            case TRACK -> {
                fillMerged(g, sections, ballastWidth, BALLAST_COLOR);
                g.setColor(SLEEPERS_COLOR);
                for (CubicCurve2D.Double section : sections) {
                    g.setStroke(fittedDashes(section, (float) sleeperLength, sleeperWidth, targetSleeperGap));
                    g.draw(section);
                }
                g.setColor(RAILS_COLOR);
                drawRails(g, sections, rail);
                g.setColor(blend(RAILS_COLOR, Color.WHITE, 0.45));
                drawRails(g, sections, railHighlight);
            }
            case TUNNEL -> {
                fillMerged(g, sections, tunnelBandWidth, TUNNEL_BAND_COLOR);
                g.setColor(TUNNEL_RAILS_COLOR);
                for (CubicCurve2D.Double section : sections) {
                    for (CubicCurve2D.Double rail : rails(section)) {
                        g.setStroke(fittedDashes(rail, 1.0f, tunnelDash, tunnelGap));
                        g.draw(rail);
                    }
                }
            }
            case FERRY -> {
                g.setColor(FERRY_LANE_COLOR);
                for (CubicCurve2D.Double section : sections) {
                    g.setStroke(fittedDashes(section, ferryLaneWidth, ferryDash, ferryGap));
                    g.draw(section);
                }
            }
        }
    }

    /**
     * Fills a band along all sections as one merged shape, so a translucent
     * color does not get darker where sections overlap. Butt caps keep the
     * ends flush with the tile edge, where the neighboring tile's band
     * continues.
     *
     * @param g the graphics context used for painting
     * @param sections the track sections to put the band under
     * @param width the width of the band
     * @param color the color of the band
     */
    private static void fillMerged(Graphics2D g, Collection<Double> sections, float width, Color color) {
        Stroke stroke = new BasicStroke(width, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND);
        Area band = new Area();
        for (CubicCurve2D.Double section : sections) {
            band.add(new Area(stroke.createStrokedShape(section)));
        }
        g.setColor(color);
        g.fill(band);
    }

    /**
     * Returns the two rails of a track section.
     *
     * @param section the center line of the section
     * @return the two rail curves
     */
    private static List<CubicCurve2D.Double> rails(CubicCurve2D.Double section) {
        float halfGauge = gauge / 2;
        return List.of(createAdjacentCurve(section, halfGauge, halfGauge),
                createAdjacentCurve(section, -halfGauge, -halfGauge));
    }

    /**
     * Draws both rails of every section with the given stroke.
     *
     * @param g the graphics context used for painting
     * @param sections the track sections whose rails are drawn
     * @param stroke the stroke to draw the rails with
     */
    private static void drawRails(Graphics2D g, Collection<Double> sections, Stroke stroke) {
        g.setStroke(stroke);
        for (CubicCurve2D.Double section : sections) {
            for (CubicCurve2D.Double rail : rails(section)) {
                g.draw(rail);
            }
        }
    }

    /**
     * Mixes two colors.
     *
     * @param from the color at weight 0
     * @param to the color at weight 1
     * @param weight how much of {@code to} to mix in, from 0 to 1
     * @return the mixed color
     */
    private static Color blend(Color from, Color to, double weight) {
        return new Color(
                (int) Math.round(from.getRed() + (to.getRed() - from.getRed()) * weight),
                (int) Math.round(from.getGreen() + (to.getGreen() - from.getGreen()) * weight),
                (int) Math.round(from.getBlue() + (to.getBlue() - from.getBlue()) * weight));
    }

    /**
     * Calculates a control point between the supplied point and tile center.
     *
     * @param from the point whose control point is calculated
     * @return the calculated control point
     */
    private Point2D.Double controlPoint(Point2D.Double from) {
        double weight = 0.3;
        double x = from.getX() * weight + TILE_SIZE * (1 - weight);
        double y = from.getY() * weight + TILE_SIZE * (1 - weight);
        return new Point2D.Double(x, y);
    }

}
