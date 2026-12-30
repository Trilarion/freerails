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

package freerails.network;

import freerails.util.serialization.SerializationFilter;

import java.time.Duration;
import java.util.List;

/**
 * The version of the protocol and the limits for the messages that client and server exchange over
 * a {@link freerails.util.net.Connection}.
 */
public final class NetworkLimits {

    /**
     * The version of the protocol. Client and server only work together if theirs is the same. It
     * covers everything that is sent, also the world and the moves. It goes up once for each release
     * in which any of that changed, see {@code docs/design/client_server.md}. A program from before
     * there was a version counts as 0.
     */
    public static final int PROTOCOL_VERSION = 1;

    /** Deserialization limits and class allowlist, applied to each received message. */
    public static final SerializationFilter MESSAGE_FILTER =
            new SerializationFilter(100, 1_000_000, 64L * 1024 * 1024, 1_000_000, List.of("freerails."));

    /**
     * How many messages from the server wait at most in a client. The client takes them once per tick
     * of its game loop, and each move of the simulation is a message, so this limits how many moves
     * per second a client can follow. The server keeps the smaller default for what clients send.
     */
    public static final int CLIENT_QUEUED_MESSAGES = 1024;

    /** The longest time each side waits for the other side's part of the log-on handshake. */
    public static final Duration LOG_ON_TIMEOUT = Duration.ofSeconds(10);

    /** Port a server listens on when none is configured. */
    public static final int DEFAULT_PORT = 55000;

    /**
     * Prevents instantiation of this constants class.
     */
    private NetworkLimits() {
    }
}
