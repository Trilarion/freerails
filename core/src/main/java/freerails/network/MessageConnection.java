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

import freerails.util.net.Connection;
import freerails.util.net.Received;
import org.tinylog.Logger;
import org.tinylog.TaggedLogger;

import java.io.IOException;
import java.io.Serializable;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * A {@link Connection} that only sends messages of one direction of the protocol and only returns
 * received messages of the other. Anything else that arrives is logged and dropped.
 *
 * @param <I> the type of the messages this side receives
 * @param <O> the type of the messages this side sends
 */
abstract sealed class MessageConnection<I extends Serializable, O extends Serializable> implements AutoCloseable
        permits ConnectionToClient, ConnectionToServer {

    private static final TaggedLogger logger = Logger.tag("Network");
    private final Connection connection;
    private final Class<I> incoming;

    /**
     * Wraps a connection.
     *
     * @param connection the connection
     * @param incoming the type of the messages this side receives
     */
    MessageConnection(Connection connection, Class<I> incoming) {
        this.connection = Objects.requireNonNull(connection, "connection");
        this.incoming = Objects.requireNonNull(incoming, "incoming");
    }

    /**
     * Sends a message.
     *
     * @param message the message
     * @throws IOException if the message cannot be sent; the connection is then closed
     * @throws IllegalStateException if the connection is closed
     */
    public void send(O message) throws IOException {
        connection.sendObject(message);
    }

    /**
     * Removes and returns the messages received so far. Anything received that is not a message of
     * this side's direction is logged and dropped.
     *
     * @return the received messages with their times of arrival, in the order they arrived
     */
    public List<Received<I>> receivedMessages() {
        List<Received<I>> messages = new ArrayList<>();
        for (Received<Serializable> received : connection.takeReceived()) {
            if (incoming.isInstance(received.message())) {
                messages.add(new Received<>(incoming.cast(received.message()), received.arrivedNanos()));
            } else {
                ignore(received.message());
            }
        }
        return messages;
    }

    /**
     * Waits for the next message, dropping anything received that is not a message of this side's
     * direction.
     *
     * @return the next message
     * @throws IllegalStateException if the connection closes before a message arrives
     */
    I awaitMessage() {
        while (true) {
            Serializable received = connection.receiveObject();
            if (incoming.isInstance(received)) {
                return incoming.cast(received);
            }
            ignore(received);
        }
    }

    /**
     * Sends an object outside the messages of this side's direction, such as a log-on request.
     *
     * @param object the object
     * @throws IOException if the object cannot be sent
     */
    void sendObject(Serializable object) throws IOException {
        connection.sendObject(object);
    }

    /**
     * Waits for the first object of the log-on handshake.
     *
     * @param type the expected type
     * @param timeout the longest time to wait
     * @param <T> the expected type
     * @return the received object
     * @throws IOException if nothing arrives in time, the connection closes, or something else arrives
     */
    <T extends Serializable> T awaitLogOn(Class<T> type, Duration timeout) throws IOException {
        Optional<Serializable> received;
        try {
            received = connection.receiveObject(timeout);
        } catch (IllegalStateException e) {
            throw new IOException("The connection closed during the log-on.", e);
        }
        if (received.isEmpty()) {
            throw new IOException("No " + type.getSimpleName() + " arrived within " + timeout.toSeconds() + " seconds.");
        }
        if (!type.isInstance(received.get())) {
            throw new IOException("Expected a " + type.getSimpleName() + " but received a "
                    + received.get().getClass().getName() + ".");
        }
        return type.cast(received.get());
    }

    /**
     * Returns whether the connection is still open.
     *
     * @return whether the connection is open
     */
    public boolean isOpen() {
        return connection.isOpen();
    }

    /**
     * Returns an unexpected failure of the reader, or {@code null} if none occurred.
     *
     * @return the reader failure, if any
     */
    public IOException getReaderFailure() {
        return connection.getReaderFailure();
    }

    /**
     * Closes the connection.
     */
    @Override
    public void close() {
        connection.close();
    }

    /**
     * Logs and drops something received that is not part of the protocol at this point.
     *
     * @param received what was received
     */
    private void ignore(Serializable received) {
        logger.warn("Ignored a received " + received.getClass().getName() + ", which is not part of the protocol.");
    }
}
