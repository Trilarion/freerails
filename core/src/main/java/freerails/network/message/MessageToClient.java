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

package freerails.network.message;

import java.io.Serializable;

/**
 * A message that the server sends to a client after the client logged on.
 *
 * <p>The client handles every kind of message in one exhaustive {@code switch} and ignores
 * anything else it receives. Moves travel as {@link MoveToClient}, the server's answers to the
 * client's own moves and move generators as {@link MoveReplyToClient}; everything else is a
 * {@link CommandToClient}.
 *
 * @see MessageToServer
 */
public sealed interface MessageToClient extends Serializable
        permits CommandToClient, MoveToClient, MoveReplyToClient {
}
