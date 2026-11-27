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

import freerails.model.terrain.TileTransition;
import freerails.model.track.TrackConfiguration;

import java.awt.*;
import java.awt.geom.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Draws the structures of bridges, stations, depots and signal towers around
 * the track drawn by {@link TrackRenderer}, in the same coordinates.
 *
 * <p>All these track types only have straight pieces and dead ends, so each
 * structure is drawn once in a local frame where the track runs along the x
 * axis through the tile center, and that frame is rotated to the track's
 * direction. Buildings stand on the local +y side, which is turned towards
 * the bottom or right of the screen. Roof faces are shaded by their direction
 * on screen, lit from the upper left like the shadow the generator adds.
 */
final class TrackStructures {

    /**
     * A structure drawn with a track type.
     */
    enum Structure {
        WOODEN_TRESTLE, STEEL_GIRDER, STONE_MASONRY, STATION, TERMINAL, DEPOT, SIGNAL_TOWER;

        /**
         * Returns the structure for a track type.
         *
         * @param trackTypeName the track type name
         * @return the structure, or {@code null} for plain track
         */
        static Structure forTrackType(String trackTypeName) {
            return switch (trackTypeName) {
                case "wooden trestle bridge" -> WOODEN_TRESTLE;
                case "steel girder bridge" -> STEEL_GIRDER;
                case "stone masonry bridge" -> STONE_MASONRY;
                case "station" -> STATION;
                case "terminal" -> TERMINAL;
                case "depot" -> DEPOT;
                case "signal tower" -> SIGNAL_TOWER;
                default -> null;
            };
        }
    }

    private static final Color TIMBER = new Color(124, 88, 56);
    private static final Color TIMBER_DARK = new Color(84, 58, 36);
    private static final Color STEEL_DECK = new Color(126, 128, 134);
    private static final Color STEEL = new Color(30, 32, 36);
    private static final Color FAR_STEEL = new Color(58, 62, 70);
    private static final Color PIER = new Color(170, 170, 172);
    /**
     * Steel girder bridge: half the deck width, where the trusses stand, the
     * height of the trusses and the height of the piers below the deck.
     */
    private static final double TRUSS_SIDE = 5;
    private static final double TRUSS_HEIGHT = 7;
    private static final double PIER_HEIGHT = 6;
    private static final Color STONE = new Color(158, 148, 132);
    private static final Color STONE_DARK = new Color(112, 104, 94);
    private static final Color PLATFORM = new Color(178, 172, 162);
    private static final Color PLATFORM_EDGE = new Color(214, 206, 150);
    private static final Color ROOF_TILES = new Color(156, 66, 52);
    private static final Color ROOF_SLATE = new Color(92, 96, 108);
    private static final Color ROOF_SHED = new Color(118, 96, 82);
    private static final Color ROOF_CABIN = new Color(70, 92, 70);
    private static final Color SIGNAL_RED = new Color(220, 40, 30);

    /**
     * Direction towards the light on screen, from the upper left.
     */
    private static final Point2D.Double TO_LIGHT = new Point2D.Double(-Math.sqrt(0.5), -Math.sqrt(0.5));

    private TrackStructures() {
    }

    /**
     * Draws the parts of a structure that lie under the track, such as a
     * bridge deck.
     *
     * @param g the graphics context, in {@link TrackRenderer} coordinates
     * @param structure the structure to draw
     * @param conf the track configuration of the tile
     */
    static void drawUnder(Graphics2D g, Structure structure, TrackConfiguration conf) {
        Frame frame = Frame.of(g, conf);
        if (frame == null) {
            return;
        }
        Graphics2D f = frame.graphics();
        double x0 = frame.x0();
        double x1 = frame.x1();
        switch (structure) {
            case WOODEN_TRESTLE -> {
                // Bents: cross timbers sticking out on both sides of the deck.
                f.setColor(TIMBER_DARK);
                for (double x : spaced(x0, x1, 6.0)) {
                    f.fill(new Rectangle2D.Double(x - 0.8, -6.5, 1.6, 13));
                }
                f.setColor(TIMBER);
                f.fill(new Rectangle2D.Double(x0, -4.2, x1 - x0, 8.4));
                f.setColor(TIMBER_DARK);
                f.setStroke(new BasicStroke(0.6f));
                f.draw(new Line2D.Double(x0, -4.2, x1, -4.2));
                f.draw(new Line2D.Double(x0, 4.2, x1, 4.2));
            }
            case STEEL_GIRDER -> {
                // Piers at both ends, reaching down on screen from the near
                // side of the deck; the neighboring bridge tile draws the
                // same pier at the shared edge.
                Point2D.Double down = screenUp(f, -PIER_HEIGHT);
                for (double x : new double[]{x0, x1}) {
                    Path2D.Double pier = new Path2D.Double();
                    pier.moveTo(x - 1.4, TRUSS_SIDE);
                    pier.lineTo(x + 1.4, TRUSS_SIDE);
                    pier.lineTo(x + 1.4 + down.x, TRUSS_SIDE + down.y);
                    pier.lineTo(x - 1.4 + down.x, TRUSS_SIDE + down.y);
                    pier.closePath();
                    f.setColor(PIER);
                    f.fill(pier);
                    f.setColor(shade(PIER, 0.7));
                    f.setStroke(new BasicStroke(0.35f));
                    f.draw(pier);
                }
                f.setColor(STEEL_DECK);
                f.fill(new Rectangle2D.Double(x0, -TRUSS_SIDE, x1 - x0, 2 * TRUSS_SIDE));
            }
            case STONE_MASONRY -> {
                // Piers with pointed cutwaters on both sides.
                f.setColor(STONE_DARK);
                for (double x : spaced(x0, x1, 10.0)) {
                    Path2D.Double piers = new Path2D.Double();
                    piers.moveTo(x - 2.2, -5.5);
                    piers.lineTo(x, -8.5);
                    piers.lineTo(x + 2.2, -5.5);
                    piers.lineTo(x + 2.2, 5.5);
                    piers.lineTo(x, 8.5);
                    piers.lineTo(x - 2.2, 5.5);
                    piers.closePath();
                    f.fill(piers);
                }
                f.setColor(STONE);
                f.fill(new Rectangle2D.Double(x0, -5.5, x1 - x0, 11));
                // Parapets with block joints.
                f.setColor(STONE_DARK);
                f.fill(new Rectangle2D.Double(x0, -5.5, x1 - x0, 1.2));
                f.fill(new Rectangle2D.Double(x0, 4.3, x1 - x0, 1.2));
                f.setColor(STONE);
                f.setStroke(new BasicStroke(0.35f));
                for (double x : spaced(x0, x1, 2.5)) {
                    f.draw(new Line2D.Double(x, -5.5, x, -4.3));
                    f.draw(new Line2D.Double(x, 4.3, x, 5.5));
                }
            }
            default -> {
            }
        }
        f.dispose();
    }

    /**
     * Draws the parts of a structure that lie on or beside the track, such
     * as a bridge truss or a station building.
     *
     * @param g the graphics context, in {@link TrackRenderer} coordinates
     * @param structure the structure to draw
     * @param conf the track configuration of the tile
     */
    static void drawOver(Graphics2D g, Structure structure, TrackConfiguration conf) {
        Frame frame = Frame.of(g, conf);
        if (frame == null) {
            return;
        }
        Graphics2D f = frame.graphics();
        double x0 = frame.x0();
        double x1 = frame.x1();
        double middle = (x0 + x1) / 2;
        switch (structure) {
            case STEEL_GIRDER -> {
                // A truss seen from the side, rising up on screen from the
                // edges of the deck. The far truss only shows its top chord,
                // tied to the near one by thin cross beams, so the track
                // stays visible.
                Point2D.Double up = screenUp(f, TRUSS_HEIGHT);
                double nearY = TRUSS_SIDE;
                double farY = -TRUSS_SIDE;
                // An even number of panels, so the zigzag of the diagonals
                // continues into the neighboring bridge tile.
                int panels = 2 * Math.max(1, (int) Math.round((x1 - x0) / 10));
                double step = (x1 - x0) / panels;

                f.setColor(FAR_STEEL);
                f.setStroke(new BasicStroke(0.35f));
                for (int i = 0; i <= panels; i++) {
                    double x = x0 + i * step + up.x;
                    f.draw(new Line2D.Double(x, farY + up.y, x, nearY + up.y));
                }
                f.setStroke(new BasicStroke(0.6f));
                f.draw(new Line2D.Double(x0 + up.x, farY + up.y, x1 + up.x, farY + up.y));

                f.setColor(STEEL);
                f.setStroke(new BasicStroke(0.8f));
                f.draw(new Line2D.Double(x0, nearY, x1, nearY));
                f.draw(new Line2D.Double(x0 + up.x, nearY + up.y, x1 + up.x, nearY + up.y));
                f.setStroke(new BasicStroke(0.45f));
                for (int i = 0; i <= panels; i++) {
                    double x = x0 + i * step;
                    f.draw(new Line2D.Double(x, nearY, x + up.x, nearY + up.y));
                    if (i < panels) {
                        // Diagonals alternate, forming a row of triangles.
                        boolean rising = i % 2 == 0;
                        double from = rising ? x : x + step;
                        double to = rising ? x + step : x;
                        f.draw(new Line2D.Double(from, nearY, to + up.x, nearY + up.y));
                    }
                }
            }
            case STATION -> {
                platform(f, x0, x1, 8.5);
                hipRoof(f, new Rectangle2D.Double(middle - 6, 11, 12, 5.5), ROOF_TILES);
            }
            case TERMINAL -> {
                platform(f, x0, x1, 8.5);
                platform(f, x0, x1, -8.5);
                hipRoof(f, new Rectangle2D.Double(middle - 9, 11, 18, 7), ROOF_TILES);
                hipRoof(f, new Rectangle2D.Double(middle - 7, -12.5, 14, 3), ROOF_SLATE);
            }
            case DEPOT -> {
                // A shed over the track, at the end of a dead end.
                double length = 14;
                double start = frame.deadEnd() ? -3 : middle - length / 2;
                Rectangle2D.Double shed = new Rectangle2D.Double(start, -6, length, 12);
                hipRoof(f, shed, ROOF_SHED);
                // Dark doorway towards the incoming track.
                f.setColor(new Color(30, 26, 24));
                f.fill(new Rectangle2D.Double(start + length - 0.8, -3.5, 0.8, 7));
            }
            case SIGNAL_TOWER -> {
                hipRoof(f, new Rectangle2D.Double(middle - 4, 6.5, 8, 6.5), ROOF_CABIN);
                // Signal post on the other side, with a red lamp.
                f.setColor(new Color(60, 60, 64));
                f.fill(new Ellipse2D.Double(middle + 2.5, -8.2, 2.4, 2.4));
                f.setStroke(new BasicStroke(0.6f));
                f.draw(new Line2D.Double(middle + 3.7, -7, middle + 3.7, -4.5));
                f.setColor(SIGNAL_RED);
                f.fill(new Ellipse2D.Double(middle + 2.9, -7.8, 1.6, 1.6));
            }
            default -> {
            }
        }
        f.dispose();
    }

    /**
     * Draws a platform with a light edge along the track.
     *
     * @param f the graphics context in the local frame
     * @param x0 the start of the track
     * @param x1 the end of the track
     * @param edge the y coordinate of the edge facing the track; the platform
     *        extends away from the track
     */
    private static void platform(Graphics2D f, double x0, double x1, double edge) {
        double width = 4;
        double y = edge > 0 ? edge : edge - width;
        f.setColor(PLATFORM);
        f.fill(new Rectangle2D.Double(x0, y, x1 - x0, width));
        f.setColor(PLATFORM_EDGE);
        f.fill(new Rectangle2D.Double(x0, edge > 0 ? edge : edge - 0.7, x1 - x0, 0.7));
    }

    /**
     * Draws a hip roof seen from above: four faces meeting at a ridge along
     * the longer side, each shaded by the direction it faces on screen.
     *
     * @param f the graphics context in the local frame
     * @param r the outline of the roof
     * @param color the roof color
     */
    private static void hipRoof(Graphics2D f, Rectangle2D.Double r, Color color) {
        boolean alongX = r.width >= r.height;
        double inset = Math.min(r.width, r.height) / 2;
        Point2D.Double a;
        Point2D.Double b;
        if (alongX) {
            a = new Point2D.Double(r.x + inset, r.getCenterY());
            b = new Point2D.Double(r.getMaxX() - inset, r.getCenterY());
        } else {
            a = new Point2D.Double(r.getCenterX(), r.y + inset);
            b = new Point2D.Double(r.getCenterX(), r.getMaxY() - inset);
        }
        Point2D.Double tl = new Point2D.Double(r.x, r.y);
        Point2D.Double tr = new Point2D.Double(r.getMaxX(), r.y);
        Point2D.Double br = new Point2D.Double(r.getMaxX(), r.getMaxY());
        Point2D.Double bl = new Point2D.Double(r.x, r.getMaxY());

        // Each face with its outward direction in the local frame.
        List<Point2D[]> faces = new ArrayList<>();
        List<Point2D.Double> normals = new ArrayList<>();
        if (alongX) {
            faces.add(new Point2D[]{tl, tr, b, a});
            faces.add(new Point2D[]{bl, br, b, a});
            faces.add(new Point2D[]{tl, bl, a});
            faces.add(new Point2D[]{tr, br, b});
        } else {
            faces.add(new Point2D[]{tl, bl, b, a});
            faces.add(new Point2D[]{tr, br, b, a});
            faces.add(new Point2D[]{tl, tr, a});
            faces.add(new Point2D[]{bl, br, b});
        }
        if (alongX) {
            normals.add(new Point2D.Double(0, -1));
            normals.add(new Point2D.Double(0, 1));
            normals.add(new Point2D.Double(-1, 0));
            normals.add(new Point2D.Double(1, 0));
        } else {
            normals.add(new Point2D.Double(-1, 0));
            normals.add(new Point2D.Double(1, 0));
            normals.add(new Point2D.Double(0, -1));
            normals.add(new Point2D.Double(0, 1));
        }
        for (int i = 0; i < faces.size(); i++) {
            Path2D.Double face = new Path2D.Double();
            Point2D[] points = faces.get(i);
            face.moveTo(points[0].getX(), points[0].getY());
            for (int j = 1; j < points.length; j++) {
                face.lineTo(points[j].getX(), points[j].getY());
            }
            face.closePath();
            f.setColor(shade(color, lighting(f, normals.get(i))));
            f.fill(face);
        }
        f.setColor(shade(color, 1.3));
        f.setStroke(new BasicStroke(0.4f));
        f.draw(new Line2D.Double(a, b));
    }

    /**
     * Returns how brightly a face is lit, from its outward direction in the
     * local frame turned into a direction on screen.
     *
     * @param f the graphics context in the local frame
     * @param normal the outward direction of the face in the local frame
     * @return a brightness factor around 1
     */
    private static double lighting(Graphics2D f, Point2D.Double normal) {
        Point2D screen = f.getTransform().deltaTransform(normal, null);
        double length = Math.hypot(screen.getX(), screen.getY());
        double dot = (screen.getX() * TO_LIGHT.x + screen.getY() * TO_LIGHT.y) / length;
        return 1 + 0.4 * dot;
    }

    /**
     * Returns the local vector that points up on screen, for drawing heights
     * seen from the side whatever the track's direction.
     *
     * @param f the graphics context in the local frame
     * @param height the length of the vector; negative points down
     * @return the vector in local coordinates
     */
    private static Point2D.Double screenUp(Graphics2D f, double height) {
        try {
            Point2D local = f.getTransform().createInverse().deltaTransform(new Point2D.Double(0, -1), null);
            double length = Math.hypot(local.getX(), local.getY());
            return new Point2D.Double(local.getX() / length * height, local.getY() / length * height);
        } catch (NoninvertibleTransformException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Scales a color's brightness.
     *
     * @param color the color
     * @param factor the brightness factor
     * @return the shaded color
     */
    private static Color shade(Color color, double factor) {
        return new Color(
                (int) Math.min(255, Math.round(color.getRed() * factor)),
                (int) Math.min(255, Math.round(color.getGreen() * factor)),
                (int) Math.min(255, Math.round(color.getBlue() * factor)));
    }

    /**
     * Returns evenly spaced positions between two ends, with half a spacing
     * before the first and after the last, so the pattern continues into the
     * neighboring tile.
     *
     * @param x0 the start
     * @param x1 the end
     * @param target the preferred spacing
     * @return the positions
     */
    private static List<Double> spaced(double x0, double x1, double target) {
        int count = Math.max(1, (int) Math.round((x1 - x0) / target));
        double step = (x1 - x0) / count;
        List<Double> positions = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            positions.add(x0 + step * (i + 0.5));
        }
        return positions;
    }

    /**
     * A local frame for a straight piece or a dead end: the track runs along
     * the x axis from {@code x0} to {@code x1}, with the tile center at the
     * origin.
     *
     * @param graphics a graphics context transformed into the frame
     * @param x0 the start of the track: the far tile edge, or 0 for a dead end
     * @param x1 the end of the track at the tile edge
     * @param deadEnd whether the track ends in the tile center
     */
    private record Frame(Graphics2D graphics, double x0, double x1, boolean deadEnd) {

        /**
         * Creates the frame for a track configuration.
         *
         * @param g the graphics context in {@link TrackRenderer} coordinates
         * @param conf the track configuration
         * @return the frame, or {@code null} if the configuration is neither a
         *         straight piece nor a dead end
         */
        static Frame of(Graphics2D g, TrackConfiguration conf) {
            List<TileTransition> present = new ArrayList<>();
            for (TileTransition direction : TileTransition.getTransitions()) {
                if (conf.contains(direction)) {
                    present.add(direction);
                }
            }
            boolean deadEnd = present.size() == 1;
            boolean straight = present.size() == 2 && present.get(1) == present.get(0).getOpposite();
            if (!deadEnd && !straight) {
                return null;
            }
            TileTransition direction = present.get(0);
            double angle = Math.atan2(direction.deltaY, direction.deltaX);
            double edge = TrackRenderer.TILE_SIZE / 2 * Math.hypot(direction.deltaX, direction.deltaY);

            Graphics2D f = (Graphics2D) g.create();
            f.translate(TrackRenderer.TILE_SIZE, TrackRenderer.TILE_SIZE);
            f.rotate(angle);
            // Turn the local +y side towards the bottom or right of the screen.
            double sideX = -Math.sin(angle);
            double sideY = Math.cos(angle);
            if (sideY < -1e-9 || (Math.abs(sideY) < 1e-9 && sideX < 0)) {
                f.scale(1, -1);
            }
            f.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            return new Frame(f, deadEnd ? 0 : -edge, edge, deadEnd);
        }
    }
}
