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

package freerails.server;

import freerails.network.ConnectionToClient;
import freerails.network.message.MessageToClient;

import java.util.*;

/**
 * The connections of the logged-on users, keyed by user id, and sending messages to them. It
 * knows nothing about accounts or log-ons: a send that fails is reported to the caller, which
 * decides what happens to the user.
 *
 * <p>This class is not thread-safe: the server's lock guards every call.
 */
final class ConnectedClients {

    private final SortedMap<Integer, ConnectionToClient> connections = new TreeMap<>();

    /**
     * Adds the connection of a user, replacing any connection the user had.
     *
     * @param userId the user id
     * @param connection the user's connection
     */
    void add(int userId, ConnectionToClient connection) {
        connections.put(userId, Objects.requireNonNull(connection, "connection"));
    }

    /**
     * Removes the connection of a user without closing it.
     *
     * @param userId the user id
     * @return the removed connection, or null if the user had none
     */
    ConnectionToClient remove(int userId) {
        return connections.remove(userId);
    }

    /**
     * Returns the id of the user whose connection this is.
     *
     * @param connection a connection
     * @return the user id, or empty if the connection belongs to no user
     */
    OptionalInt userIdOf(ConnectionToClient connection) {
        for (Map.Entry<Integer, ConnectionToClient> entry : connections.entrySet()) {
            if (entry.getValue() == connection) {
                return OptionalInt.of(entry.getKey());
            }
        }
        return OptionalInt.empty();
    }

    /**
     * Returns the connections, ordered by user id, as a copy that later changes do not affect.
     *
     * @return the connections
     */
    List<ConnectionToClient> snapshot() {
        return List.copyOf(connections.values());
    }

    /**
     * Returns the number of connections that are open.
     *
     * @return the number of open connections
     */
    int countOpen() {
        int open = 0;
        for (ConnectionToClient connection : connections.values()) {
            if (connection.isOpen()) {
                open++;
            }
        }
        return open;
    }

    /**
     * Sends a message to every connection except one.
     *
     * @param message the message
     * @param except the connection not to send to, or null to send to all
     * @return the ids of the users whose connection failed to send, ordered by user id
     */
    List<Integer> sendToAll(MessageToClient message, ConnectionToClient except) {
        return sendToEach(connections.keySet(), message, except);
    }

    /**
     * Sends a message to the connections of some users, except one connection.
     *
     * @param userIds the users to send to; users without a connection are skipped
     * @param message the message
     * @param except the connection not to send to, or null to send to all of them
     * @return the ids of the users whose connection failed to send
     */
    List<Integer> sendToEach(Collection<Integer> userIds, MessageToClient message, ConnectionToClient except) {
        List<Integer> failed = new ArrayList<>();
        for (int userId : List.copyOf(userIds)) {
            ConnectionToClient connection = connections.get(userId);
            if (connection != null && connection != except) {
                try {
                    connection.send(message);
                } catch (Exception e) {
                    failed.add(userId);
                }
            }
        }
        return failed;
    }

    /**
     * Sends a message to one user.
     *
     * @param userId the user id
     * @param message the message
     * @return false if the connection failed to send; true if it sent or the user has none
     */
    boolean sendTo(int userId, MessageToClient message) {
        ConnectionToClient connection = connections.get(userId);
        if (connection == null) {
            return true;
        }
        try {
            connection.send(message);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

}
