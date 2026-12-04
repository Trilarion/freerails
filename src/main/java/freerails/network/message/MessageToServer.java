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
 * A message that a client sends to the server after it logged on.
 *
 * <p>The server handles every kind of message in one exhaustive {@code switch} and ignores
 * anything else it receives. Game actions travel as {@link MoveToServer} and
 * {@link MoveGeneratorToServer}; everything else is a {@link CommandToServer}.
 *
 * @see MessageToClient
 */
public sealed interface MessageToServer extends Serializable
        permits CommandToServer, MoveToServer, MoveGeneratorToServer {
}
