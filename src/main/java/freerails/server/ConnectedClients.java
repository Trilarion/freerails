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
 * The connections of the logged-on players, keyed by player id, and sending messages to them. It
 * knows nothing about accounts or log-ons: a send that fails is reported to the caller, which
 * decides what happens to the player.
 *
 * <p>This class is not thread-safe: the server's lock guards every call.
 */
final class ConnectedClients {

    private final SortedMap<Integer, ConnectionToClient> connections = new TreeMap<>();

    /**
     * Adds the connection of a player, replacing any connection the player had.
     *
     * @param playerId the player id
     * @param connection the player's connection
     */
    void add(int playerId, ConnectionToClient connection) {
        connections.put(playerId, Objects.requireNonNull(connection, "connection"));
    }

    /**
     * Removes the connection of a player without closing it.
     *
     * @param playerId the player id
     * @return the removed connection, or null if the player had none
     */
    ConnectionToClient remove(int playerId) {
        return connections.remove(playerId);
    }

    /**
     * Returns the id of the player whose connection this is.
     *
     * @param connection a connection
     * @return the player id, or empty if the connection belongs to no player
     */
    OptionalInt playerIdOf(ConnectionToClient connection) {
        for (Map.Entry<Integer, ConnectionToClient> entry : connections.entrySet()) {
            if (entry.getValue() == connection) {
                return OptionalInt.of(entry.getKey());
            }
        }
        return OptionalInt.empty();
    }

    /**
     * Returns the connections, ordered by player id, as a copy that later changes do not affect.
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
     * @return the ids of the players whose connection failed to send, ordered by player id
     */
    List<Integer> sendToAll(MessageToClient message, ConnectionToClient except) {
        List<Integer> failed = new ArrayList<>();
        for (Map.Entry<Integer, ConnectionToClient> entry : connections.entrySet()) {
            ConnectionToClient connection = entry.getValue();
            if (connection != except) {
                try {
                    connection.send(message);
                } catch (Exception e) {
                    failed.add(entry.getKey());
                }
            }
        }
        return failed;
    }

    /**
     * Sends a message to one player.
     *
     * @param playerId the player id
     * @param message the message
     * @return false if the connection failed to send; true if it sent or the player has none
     */
    boolean sendTo(int playerId, MessageToClient message) {
        ConnectionToClient connection = connections.get(playerId);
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

    /**
     * Gives the connections new player ids, for example after a game was loaded. A connection
     * whose old id is mapped keeps going under the new id; every other connection is removed and
     * closed.
     *
     * @param newIds the new id for each old id that is kept
     */
    void renumber(Map<Integer, Integer> newIds) {
        SortedMap<Integer, ConnectionToClient> renumbered = new TreeMap<>();
        for (Map.Entry<Integer, ConnectionToClient> entry : connections.entrySet()) {
            Integer newId = newIds.get(entry.getKey());
            ConnectionToClient connection = entry.getValue();
            if (newId != null) {
                renumbered.put(newId, connection);
            } else if (connection.isOpen()) {
                connection.close();
            }
        }
        connections.clear();
        connections.putAll(renumbered);
    }
}
