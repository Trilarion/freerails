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

import freerails.move.MoveGenerator;

import java.io.Serial;
import java.util.Objects;

/**
 * A move generator that a client wants the server to run. The server generates the move from its
 * own world for the player of the connection it arrived on, and answers with a
 * {@link MoveReplyToClient}.
 *
 * @param generator the move generator
 */
public record MoveGeneratorToServer(MoveGenerator generator) implements MessageToServer {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Creates the message.
     *
     * @param generator the move generator
     * @throws NullPointerException if the generator is null
     */
    public MoveGeneratorToServer {
        Objects.requireNonNull(generator, "generator");
    }
}
