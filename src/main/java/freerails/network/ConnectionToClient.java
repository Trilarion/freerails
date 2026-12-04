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
import java.net.Socket;
import java.time.Duration;

/**
 * The server's connection to one client. It starts with the log-on handshake: the client sends a
 * {@link LogOnRequest}, which the server answers with a {@link LogOnResponse}. After that, it only
 * sends {@link MessageToClient}s and only returns received {@link MessageToServer}s.
 */
public final class ConnectionToClient extends MessageConnection<MessageToServer, MessageToClient> {

    /**
     * Wraps a connection.
     *
     * @param connection the connection
     */
    ConnectionToClient(Connection connection) {
        super(connection, MessageToServer.class);
    }

    /**
     * Creates the connection for a socket that a client connected, with the limits for received
     * messages ({@link NetworkLimits#MESSAGE_FILTER}).
     *
     * @param socket the connected socket
     * @return the connection
     * @throws IOException if the connection cannot be set up
     */
    public static ConnectionToClient accept(Socket socket) throws IOException {
        return new ConnectionToClient(Connection.make(socket, NetworkLimits.MESSAGE_FILTER));
    }

    /**
     * Waits for the client's log-on request, at most {@link NetworkLimits#LOG_ON_TIMEOUT}.
     *
     * @return the log-on request
     * @throws IOException if no request arrives in time, the connection closes, or the client
     *                     sends something else first
     */
    public LogOnRequest awaitLogOnRequest() throws IOException {
        return awaitLogOnRequest(NetworkLimits.LOG_ON_TIMEOUT);
    }

    /**
     * Waits for the client's log-on request.
     *
     * @param timeout the longest time to wait
     * @return the log-on request
     * @throws IOException if no request arrives in time, the connection closes, or the client
     *                     sends something else first
     */
    LogOnRequest awaitLogOnRequest(Duration timeout) throws IOException {
        return awaitLogOn(LogOnRequest.class, timeout);
    }

    /**
     * Answers the client's log-on request.
     *
     * @param response the answer
     * @throws IOException if the answer cannot be sent
     */
    public void answerLogOn(LogOnResponse response) throws IOException {
        sendObject(response);
    }
}
