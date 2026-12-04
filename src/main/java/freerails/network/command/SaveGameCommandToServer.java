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

package freerails.network.command;

import java.io.IOException;
import java.io.Serial;
import java.util.Objects;

/**
 * A request to save the game.
 *
 * @param filename saved-game name or path understood by the server
 */
public record SaveGameCommandToServer(String filename) implements CommandToServer {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Creates a request to save the current game under the given name.
     *
     * @param filename saved-game name or path understood by the server
     * @throws NullPointerException if the filename is null
     */
    public SaveGameCommandToServer {
        Objects.requireNonNull(filename, "filename");
    }

    /**
     * Asks the server to save the current game.
     *
     * @param server server that performs the save
     * @throws IOException if the game cannot be written
     */
    @Override
    public void execute(ServerCommandTarget server) throws IOException {
        server.saveGame(filename);
    }
}
