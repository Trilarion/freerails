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

package freerails.client.viewmodel.launcher;

/**
 * What the launcher starts: a game hosted on this computer, a game on another server, or a
 * server without a local player.
 */
public enum LaunchMode {

    /**
     * Hosts a network game on this computer and plays in it.
     */
    HOST_GAME,

    /**
     * Joins a network game hosted elsewhere.
     */
    JOIN_GAME,

    /**
     * Runs only the server, without a local player.
     */
    SERVER_ONLY
}
