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

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * What the painters of a look share: the fine structures of the ground and the pictures of the
 * trees. Each is made when it is needed first. Safe for use by several threads.
 */
final class PainterResources {

    /** The structures are the same for every look and game. */
    private static final Map<ZoomLevel, DetailTexture> TEXTURES = new ConcurrentHashMap<>();

    private final Palette palette;
    private final Map<ZoomLevel, TreeSprites> trees = new ConcurrentHashMap<>();

    /**
     * Creates the resources of a look.
     *
     * @param style the look
     */
    PainterResources(TerrainStyle style) {
        palette = style.palette();
    }

    /**
     * Returns the fine structures of a zoom level.
     *
     * @param zoom the zoom level
     * @return the texture
     */
    DetailTexture texture(ZoomLevel zoom) {
        return TEXTURES.computeIfAbsent(zoom, DetailTexture::of);
    }

    /**
     * Returns the pictures of the trees at a zoom level.
     *
     * @param zoom the zoom level
     * @return the pictures
     */
    TreeSprites trees(ZoomLevel zoom) {
        return trees.computeIfAbsent(zoom, level -> new TreeSprites(level, palette));
    }
}
