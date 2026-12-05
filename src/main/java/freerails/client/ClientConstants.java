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

package freerails.client;

/**
 * Resource locations of the client: graphics and sounds.
 */
public final class ClientConstants {

    /**
     * Classpath folder of the client graphics.
     */
    public static final String GRAPHICS_PATH = "/freerails/client/graphics/";

    /**
     * Name of the icon folder inside {@link #GRAPHICS_PATH}.
     */
    public static final String ICONS_FOLDER_NAME = "icons";

    private static final String PATH_SOUNDS = "/freerails/client/sounds/";

    /**
     * Sound played for income from deliveries.
     */
    public static final String SOUND_CASH = PATH_SOUNDS + "cash.wav";

    /**
     * Sound played when track is built.
     */
    public static final String SOUND_BUILD_TRACK = PATH_SOUNDS + "buildtrack.wav";

    /**
     * Sound played when track is removed.
     */
    public static final String SOUND_REMOVE_TRACK = PATH_SOUNDS + "removetrack.wav";

    /**
     * Sound played when a train leaves a station.
     */
    public static final String SOUND_WHISTLE = PATH_SOUNDS + "whistle.wav";

    private ClientConstants() {
    }
}
