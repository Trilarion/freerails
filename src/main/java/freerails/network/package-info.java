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
 * The protocol between client and server: the log-on request and response
 * ({@link freerails.network.LogOnCredentials}, {@link freerails.network.LogOnResponse}),
 * the server's reply to a move generator ({@link freerails.network.MoveGeneratorReply}),
 * and the limits for received messages ({@link freerails.network.NetworkLimits}).
 * Commands that control the session are in {@link freerails.network.command}; game
 * actions are {@link freerails.move.Move}s and {@link freerails.move.MoveGenerator}s.
 *
 * @see <a href="https://github.com/Trilarion/freerails/blob/master/docs/development.md">Package responsibilities and contracts</a>
 */
package freerails.network;