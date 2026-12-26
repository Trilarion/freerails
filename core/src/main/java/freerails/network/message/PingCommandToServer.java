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

import java.io.Serial;

/**
 * Asks the server for an answer, so that the client can measure the round trip. Every client may.
 * The server answers the sender with a {@link PongCommandToClient}, in its turn among the other
 * messages.
 *
 * @param sentNanos when the client sent this, on the client's own clock; it means nothing to the
 *                  server, which only returns it
 */
public record PingCommandToServer(long sentNanos) implements CommandToServer {

    @Serial
    private static final long serialVersionUID = 1L;
}
