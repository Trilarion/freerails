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
import freerails.client.render.map.MapOverlay;
import freerails.client.render.map.Painter;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;

/**
 * Paints the messages to the player on the visible part of the map: the quick message at the
 * top left, one line under the other, and the permanent message large in the middle.
 */
public class MessageRenderer implements Painter {

    private static final Font USER_MESSAGE_FONT = new Font("Arial", Font.PLAIN, 12);
    private static final Font LARGE_MESSAGE_FONT = new Font("Arial", Font.PLAIN, 24);

    /** Creates a message renderer. */
    public MessageRenderer() {}

    /**
     * Paints the messages of the overlay.
     *
     * @param graphics the graphics context used for drawing
     * @param visible the visible part of the map
     * @param overlay holds the messages
     * @param zoom the zoom level
     */
    @Override
    public void paint(Graphics2D graphics, Rectangle visible, MapOverlay overlay, ZoomLevel zoom) {
        String quickMessage = overlay.quickMessage();
        String permanentMessage = overlay.permanentMessage();
        graphics.setColor(Color.WHITE);
        graphics.setFont(USER_MESSAGE_FONT);
        if (quickMessage != null) {
            int line = 0;
            for (String text : quickMessage.split("\\R")) {
                graphics.drawString(text, visible.x + 50, visible.y + 50 + line++ * 20);
            }
        }
        if (permanentMessage != null) {
            graphics.setFont(LARGE_MESSAGE_FONT);
            int textWidth = graphics.getFontMetrics().stringWidth(permanentMessage);
            int textHeight = graphics.getFontMetrics().getHeight();
            graphics.setColor(Color.LIGHT_GRAY);
            graphics.drawString(permanentMessage,
                    visible.x + (visible.width - textWidth) / 2,
                    visible.y + (visible.height - textHeight) / 2);
        }
    }
}
