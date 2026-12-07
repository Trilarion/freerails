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

import freerails.client.render.asset.GraphicsAssets;
import freerails.client.render.asset.TileGeometry;
import freerails.client.render.map.MapOverlay;
import freerails.client.render.map.Painter;
import freerails.client.render.track.BuildTrackRenderer;
import freerails.util.geometry.IntPoint2D;

import java.awt.*;
import java.awt.font.FontRenderContext;
import java.awt.font.TextLayout;
import java.io.IOException;

/**
 * Paints the cursor of the overlay on the map, with its message below it and a dot at the
 * tile track is planned to.
 */
public class CursorRenderer implements Painter {

    private static final int BIG_DOT_WIDTH = 12;
    private static final Font MESSAGE_FONT = new Font("Arial", Font.PLAIN, 12);

    private final Image buildTrack, upgradeTrack, removeTrack, infoMode;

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
        buildTrack = graphicsAssets.getImage("cursor/buildtrack.png");
        upgradeTrack = graphicsAssets.getImage("cursor/upgradetrack.png");
        removeTrack = graphicsAssets.getImage("cursor/removetrack.png");
        infoMode = graphicsAssets.getImage("cursor/infomode.png");
    }

    /**
     * Paints the cursor. The cursor blinks once it has stayed on a tile.
     *
     * @param g the graphics object to paint the cursor on
     * @param newVisibleRectangle not used; the cursor is always painted
     * @param overlay holds the cursor, its message, the build mode, and the target tile
     */
    @Override
    public void paint(Graphics2D g, Rectangle newVisibleRectangle, MapOverlay overlay) {
        int tileSize = TileGeometry.TILE_PIXEL_SIZE;
        IntPoint2D cursorMapPosition = overlay.cursor();

        // Has the cursor moved since we last painted it?
        if (!cursorMapPosition.equals(lastCursorPosition)) {
            lastCursorPosition = cursorMapPosition;
            timeArrived = System.currentTimeMillis();
        }

        int x = cursorMapPosition.x() * tileSize;
        int y = cursorMapPosition.y() * tileSize;

        Image cursor = switch (overlay.buildMode()) {
            case BUILD_TRACK, BUILD_STATION -> buildTrack;
            case REMOVE_TRACK -> removeTrack;
            case UPGRADE_TRACK -> upgradeTrack;
            case INSPECT -> infoMode;
        };

        long time = System.currentTimeMillis() - timeArrived;
        boolean show = (time / 500) % 2 == 0;
        if (show) {
            g.drawImage(cursor, x, y, tileSize, tileSize, null);
        }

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

}
