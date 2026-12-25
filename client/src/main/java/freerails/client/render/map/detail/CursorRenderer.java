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

package freerails.client.render.map.detail;

import freerails.client.render.asset.ZoomLevel;
import freerails.client.render.asset.ZoomedImage;
import freerails.client.render.map.MapOverlay;
import freerails.client.render.map.Painter;
import freerails.client.service.construction.StationPreview;
import freerails.util.geometry.IntPoint2D;
import freerails.client.render.GraphicsAssets;

import java.awt.*;
import java.awt.font.FontRenderContext;
import java.awt.font.TextLayout;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;

/**
 * Paints the cursor of the overlay on the map, with its message below it and a dot at the
 * tile track is planned to.
 */
public class CursorRenderer implements Painter {

    private static final int BIG_DOT_WIDTH = 12;
    /** How long the cursor takes to fade and come back, in ms, and its opacity when it is faintest. */
    private static final int PULSE_DURATION = 1000;
    private static final double MIN_OPACITY = 0.5;
    private static final Font MESSAGE_FONT = new Font("Arial", Font.PLAIN, 12);

    /** The red of a station that cannot be built at the cursor. */
    private static final Color NOT_BUILDABLE = new Color(0xe0, 0x30, 0x30);

    private final ZoomedImage buildTrack, upgradeTrack, removeTrack, infoMode, notBuildable;

    /**
     * The location of the cursor last time the cursor was painted.
     */
    private IntPoint2D lastCursorPosition = new IntPoint2D();

    /**
     * The time in ms the cursor arrived at its current position.
     */
    private long timeArrived = 0;

    /**
     * Creates a new CursorRenderer.
     *
     * @param graphicsAssets provides the cursor images
     * @throws IOException if a cursor image cannot be loaded
     */
    public CursorRenderer(GraphicsAssets graphicsAssets) throws IOException {
        buildTrack = new ZoomedImage(graphicsAssets.getImage("cursor/buildtrack.png"));
        upgradeTrack = new ZoomedImage(graphicsAssets.getImage("cursor/upgradetrack.png"));
        removeTrack = new ZoomedImage(graphicsAssets.getImage("cursor/removetrack.png"));
        infoMode = new ZoomedImage(graphicsAssets.getImage("cursor/infomode.png"));
        notBuildable = new ZoomedImage(tinted(buildTrack.at(ZoomLevel.CLOSE), NOT_BUILDABLE));
    }

    /**
     * Paints the area a station at the cursor would serve: white if the station can be built
     * there, red if not.
     *
     * @param g the graphics
     * @param cursor the cursor tile
     * @param preview the radius and whether the station can be built
     * @param tileSize the size of a tile in pixels
     */
    private static void paintStationRadius(Graphics2D g, IntPoint2D cursor, StationPreview preview, int tileSize) {
        int radius = preview.radius();
        int size = (radius * 2 + 1) * tileSize;
        RoundRectangle2D area = new RoundRectangle2D.Double((cursor.x() - radius) * tileSize,
                (cursor.y() - radius) * tileSize, size, size, 10, 10);
        Color color = preview.buildable() ? Color.WHITE : NOT_BUILDABLE;
        Object antialiasing = g.getRenderingHint(RenderingHints.KEY_ANTIALIASING);
        Stroke stroke = g.getStroke();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), 40));
        g.fill(area);
        g.setColor(color);
        g.setStroke(new BasicStroke(2));
        g.draw(area);
        g.setStroke(stroke);
        if (antialiasing != null) {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, antialiasing);
        }
    }

    /**
     * Returns a copy of an image in one color, keeping its transparency.
     *
     * @param image the image
     * @param color the color
     * @return the copy
     */
    private static Image tinted(Image image, Color color) {
        int width = Math.max(1, image.getWidth(null));
        int height = Math.max(1, image.getHeight(null));
        BufferedImage copy = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = copy.createGraphics();
        try {
            g.drawImage(image, 0, 0, null);
            g.setComposite(AlphaComposite.SrcAtop);
            g.setColor(color);
            g.fillRect(0, 0, width, height);
        } finally {
            g.dispose();
        }
        return copy;
    }

    /**
     * Paints the cursor. While the cursor stays on a tile it pulses, starting fully visible.
     *
     * @param g the graphics object to paint the cursor on
     * @param newVisibleRectangle not used; the cursor is always painted
     * @param overlay holds the cursor, its message, the build mode, and the target tile
     * @param zoom the zoom level
     */
    @Override
    public void paint(Graphics2D g, Rectangle newVisibleRectangle, MapOverlay overlay, ZoomLevel zoom) {
        int tileSize = zoom.tileSize();
        IntPoint2D cursorMapPosition = overlay.cursor();

        // Has the cursor moved since we last painted it?
        if (!cursorMapPosition.equals(lastCursorPosition)) {
            lastCursorPosition = cursorMapPosition;
            timeArrived = System.currentTimeMillis();
        }

        int x = cursorMapPosition.x() * tileSize;
        int y = cursorMapPosition.y() * tileSize;

        StationPreview preview = overlay.stationPreview();
        if (preview != null) {
            paintStationRadius(g, cursorMapPosition, preview, tileSize);
        }
        ZoomedImage cursor = switch (overlay.buildMode()) {
            case BUILD_TRACK -> buildTrack;
            case BUILD_STATION -> preview == null || preview.buildable() ? buildTrack : notBuildable;
            case REMOVE_TRACK -> removeTrack;
            case UPGRADE_TRACK -> upgradeTrack;
            case INSPECT -> infoMode;
        };

        long time = System.currentTimeMillis() - timeArrived;
        Composite composite = g.getComposite();
        g.setComposite(AlphaComposite.SrcOver.derive(opacity(time)));
        // From far away the cursor is larger than its tile, or it would be hard to find.
        ZoomLevel cursorZoom = zoom == ZoomLevel.FAR ? ZoomLevel.MEDIUM : zoom;
        int cursorSize = cursorZoom.tileSize();
        int cursorMargin = (tileSize - cursorSize) / 2;
        g.drawImage(cursor.at(cursorZoom), x + cursorMargin, y + cursorMargin, cursorSize, cursorSize, null);
        g.setComposite(composite);

        // Second, draw a message below the cursor if appropriate.
        String message = overlay.cursorMessage();
        if (null != message && !message.isEmpty()) {
            FontRenderContext frc = g.getFontRenderContext();
            TextLayout layout = new TextLayout(message, MESSAGE_FONT, frc);

            // We want the message to be centered below the cursor.
            float visibleAdvance = layout.getVisibleAdvance();
            float textX = x + (float) tileSize / 2 - visibleAdvance / 2;
            float textY = y + tileSize + MESSAGE_FONT.getSize() + 5;
            g.setColor(Color.white);
            layout.draw(g, textX, textY);
        }

        // Draw a big white dot at the target point.
        IntPoint2D targetPoint = overlay.targetPoint();
        if (null != targetPoint) {
            time = System.currentTimeMillis();
            int dotSize = time % 500 > 250 ? BIG_DOT_WIDTH : BuildTrackRenderer.SMALL_DOT_WIDTH;
            g.setColor(Color.WHITE);
            x = targetPoint.x() * tileSize + (tileSize - dotSize) / 2;
            y = targetPoint.y() * tileSize + (tileSize - dotSize) / 2;
            g.fillOval(x, y, dotSize, dotSize);
        }
    }

    /**
     * Returns the opacity of the pulsing cursor.
     *
     * @param time how long the cursor has been on its tile, in ms
     * @return the opacity, from {@link #MIN_OPACITY} to 1
     */
    private static float opacity(long time) {
        double wave = (1 + Math.cos(2 * Math.PI * time / PULSE_DURATION)) / 2;
        return (float) (MIN_OPACITY + (1 - MIN_OPACITY) * wave);
    }

}
