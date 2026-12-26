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

import freerails.network.message.MessageToClient;
import freerails.network.message.MessageToServer;
import freerails.util.net.Connection;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.time.Duration;

/**
 * A client's connection to the server. It starts with the log-on handshake: the client sends a
 * {@link LogOnRequest}, which the server answers with a {@link LogOnResponse}. After that, it only
 * sends {@link MessageToServer}s and only returns received {@link MessageToClient}s.
 */
public final class ConnectionToServer extends MessageConnection<MessageToClient, MessageToServer> {

    /**
     * Wraps a connection.
     *
     * @param connection the connection
     */
    ConnectionToServer(Connection connection) {
        super(connection, MessageToClient.class);
    }

    /**
     * Connects to a server, with the limits for received messages
     * ({@link NetworkLimits#MESSAGE_FILTER} and {@link NetworkLimits#CLIENT_QUEUED_MESSAGES}).
     *
     * @param address the server's address
     * @return the connection
     * @throws IOException if the server cannot be reached
     */
    public static ConnectionToServer connect(InetSocketAddress address) throws IOException {
        return new ConnectionToServer(Connection.make(address, NetworkLimits.MESSAGE_FILTER,
                NetworkLimits.CLIENT_QUEUED_MESSAGES));
    }

    /**
     * Logs on and waits for the server's answer, at most {@link NetworkLimits#LOG_ON_TIMEOUT}.
     *
     * @param request the log-on request
     * @return the server's answer
     * @throws IOException if the request cannot be sent, no answer arrives in time, the connection
     *                     closes, or the server sends something else first
     */
    public LogOnResponse logOn(LogOnRequest request) throws IOException {
        return logOn(request, NetworkLimits.LOG_ON_TIMEOUT);
    }

    /**
     * Logs on and waits for the server's answer.
     *
     * @param request the log-on request
     * @param timeout the longest time to wait for the answer
     * @return the server's answer
     * @throws IOException if the request cannot be sent, no answer arrives in time, the connection
     *                     closes, or the server sends something else first
     */
    LogOnResponse logOn(LogOnRequest request, Duration timeout) throws IOException {
        sendObject(request);
        return awaitLogOn(LogOnResponse.class, timeout);
    }

    /**
     * Waits for the next message from the server.
     *
     * @return the next message
     * @throws IllegalStateException if the connection closes before a message arrives
     */
    @Override
    public MessageToClient awaitMessage() {
        return super.awaitMessage();
    }
}
