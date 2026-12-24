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

package freerails.server.storage;

import java.util.Objects;

/**
 * An entry in the list of the games a {@link GameStore} holds.
 *
 * @param name the name, which is unique in the store
 * @param savedGame true for a saved game, which has game state and can be continued; false for a
 * scenario, from which only new games start
 */
public record GameEntry(String name, boolean savedGame) {

    /**
     * Checks that there is a name.
     */
    public GameEntry {
        Objects.requireNonNull(name, "name");
    }
}
