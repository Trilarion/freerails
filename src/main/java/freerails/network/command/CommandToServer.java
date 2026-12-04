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
import java.io.Serializable;

/**
 * Defines a command sent from a client to the server.
 *
 * <p>Commands control the session, for example starting, loading, or saving a
 * game. They are deliberately not moves: changes to the game world are sent as
 * {@link freerails.move.Move}s, which the server checks and broadcasts.
 *
 * <p>The server does not reply to a command. When a command fails, the server
 * logs the failure and shows it to the player who sent the command.
 *
 * @see CommandToClient
 */
public interface CommandToServer extends Serializable {

    /**
     * Executes this command on the server.
     *
     * @param server server receiving the command
     * @throws IOException if the command fails because of an input/output error
     */
    void execute(ServerCommandTarget server) throws IOException;
}