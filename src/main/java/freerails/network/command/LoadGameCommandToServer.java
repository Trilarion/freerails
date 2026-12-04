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
 * Request to load a game.
 *
 * @param filename saved-game name or path understood by the server
 */
public record LoadGameCommandToServer(String filename) implements CommandToServer {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Creates a request to load the named saved game.
     *
     * @param filename saved-game name or path understood by the server
     * @throws NullPointerException if the filename is null
     */
    public LoadGameCommandToServer {
        Objects.requireNonNull(filename, "filename");
    }

    /**
     * Asks the server to load the requested saved game.
     *
     * @param server server that performs the load
     * @throws IOException if the saved game cannot be read
     */
    @Override
    public void execute(ServerCommandTarget server) throws IOException {
        server.loadGame(filename);
    }
}
