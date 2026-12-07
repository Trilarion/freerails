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

package freerails.client.service.audio;

/**
 * The sounds of the game, each with its classpath resource.
 */
public enum Sound {

    /** Income from deliveries. */
    CASH("cash.wav"),
    /** Track is built. */
    BUILD_TRACK("buildtrack.wav"),
    /** Track is removed. */
    REMOVE_TRACK("removetrack.wav"),
    /** A train leaves a station. */
    WHISTLE("whistle.wav");

    private static final String FOLDER = "/freerails/client/sounds/";

    private final String resource;

    /**
     * Creates a sound.
     *
     * @param fileName the file name inside the sound folder
     */
    Sound(String fileName) {
        resource = FOLDER + fileName;
    }

    /**
     * Returns the classpath resource of the sound.
     *
     * @return the resource path
     */
    public String resource() {
        return resource;
    }
}
