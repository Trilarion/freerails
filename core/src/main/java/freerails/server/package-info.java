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

/**
 * Provides the game server ({@link freerails.server.GameServer}): it holds the authoritative world,
 * lets clients log on to its lobby with a token and then join the game by taking a seat ({@code Lobby}); a server runs
 * one game at a time. It keeps their connections ({@code ConnectedClients}),
 * and executes the moves and commands they send. A {@link freerails.server.ServerHost} runs it.
 * The running game is advanced by {@code server.simulation}; what the server needs from storage
 * is defined in {@code server.storage}. Client/server messages and connection-level data are
 * defined in the network packages.
 *
 * @see <a href="https://github.com/Trilarion/freerails/blob/master/docs/design/architecture_core.md">Package responsibilities and contracts</a>
 */
package freerails.server;
