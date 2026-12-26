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

package freerails.client.render.frame;

import freerails.client.render.asset.ZoomLevel;

/**
 * The pixels of a rendered map frame, ready to be shown by the user interface. The background and
 * what moves on it cover more than the visible part, so that the map can scroll until the next frame.
 *
 * @param zoom the zoom level of the frame
 * @param x the left edge of the area on which what moves is rendered, in map pixels
 * @param y the top edge of that area, in map pixels
 * @param width the width of that area
 * @param height the height of that area
 * @param backgroundX the left edge of the rendered background
 * @param backgroundY the top edge of the rendered background
 * @param backgroundWidth the width of the rendered background
 * @param backgroundHeight the height of the rendered background
 * @param backgroundPixels the premultiplied ARGB pixels of the background, or {@code null} if the last one
 *                         still covers enough
 * @param dynamicPixels the premultiplied ARGB pixels of what moves
 * @param overviewWidth the width of the overview map
 * @param overviewHeight the height of the overview map
 * @param overviewPixels the premultiplied ARGB pixels of the overview map, or {@code null} if it did not change
 * @param viewportX the left edge of the visible part on the overview map
 * @param viewportY the top edge of the visible part on the overview map
 * @param viewportWidth the width of the visible part on the overview map
 * @param viewportHeight the height of the visible part on the overview map
 * @param quickMessage the quick message to the player, or {@code null}
 * @param permanentMessage the permanent message to the player, or {@code null}
 */
public record RenderedFrame(
        ZoomLevel zoom,
        int x,
        int y,
        int width,
        int height,
        int backgroundX,
        int backgroundY,
        int backgroundWidth,
        int backgroundHeight,
        int[] backgroundPixels,
        int[] dynamicPixels,
        int overviewWidth,
        int overviewHeight,
        int[] overviewPixels,
        double viewportX,
        double viewportY,
        double viewportWidth,
        double viewportHeight,
        String quickMessage,
        String permanentMessage) {
}
