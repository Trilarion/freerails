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

/**
 * Asks the server for its world. A client sends it when its own world may no longer match the
 * server's, which is authoritative. The server needs the sending connection to answer, so it
 * answers this command itself with a {@link ResyncWorldCommandToClient} to that connection only,
 * rather than through {@link #execute(ServerControlInterface)}.
 */
public record RequestWorldCommandToServer() implements CommandToServer {

    /**
     * Does nothing; the server sends its world to the requesting connection.
     *
     * @param server server control interface receiving the command
     * @return successful status
     */
    @Override
    public CommandStatus execute(ServerControlInterface server) {
        return new CommandStatus(true);
    }
}
