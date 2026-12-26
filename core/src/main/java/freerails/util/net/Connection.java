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

package freerails.util.net;


import freerails.util.serialization.SerializationUtils;
import java.util.Objects;
import java.io.*;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;

/**
 * Sends serializable objects over a socket and queues objects received by a
 * dedicated reader thread.
 *
 * <p>Each message travels as its own block: its length, then the message
 * serialized by its own object stream. The receiver refuses a block that is
 * too long before reading it, and decodes each block with its own object
 * stream and the input filter given when the connection is made. The JDK
 * counts the references and bytes that a filter limits over the whole life of
 * an object stream, so one stream per message makes these limits apply to each
 * message rather than to the whole connection, which a long-lived connection
 * would otherwise exceed. It also means a message never refers back to an
 * object sent earlier, so the receiver always gets the current state and
 * neither end keeps earlier messages.
 */
public class Connection implements AutoCloseable {

    /** The longest message block the receiver accepts, in bytes. */
    static final int MAX_MESSAGE_BYTES = 64 * 1024 * 1024;
    /** How many received messages wait at most, unless the connection is made with another limit. */
    private static final int DEFAULT_QUEUED_MESSAGES = 32;

    private final ObjectInputFilter inputFilter;
    private final Socket socket;
    private final DataOutputStream out;
    private final DataInputStream in;
    private final BlockingQueue<Received<Serializable>> receivedObjects;
    private final Thread readerThread;
    private volatile boolean open;
    private volatile IOException readerFailure;

    /**
     * Initializes the block streams and starts the inbound reader for a connected socket.
     *
     * @param socket connected socket to wrap
     * @param inputFilter filter applied to each received message
     * @param maxQueuedMessages how many received messages wait at most before reading pauses
     * @throws IOException if the streams cannot be initialized
     * @throws IllegalArgumentException if the socket is not open and connected, or the limit is not positive
     */
    private Connection(Socket socket, ObjectInputFilter inputFilter, int maxQueuedMessages) throws IOException {
        Objects.requireNonNull(socket);
        receivedObjects = new LinkedBlockingQueue<>(maxQueuedMessages);
        this.inputFilter = Objects.requireNonNull(inputFilter, "inputFilter");
        if (!socket.isConnected() || socket.isClosed()) {
            throw new IllegalArgumentException("Socket is not open or connected.");
        }
        this.socket = socket;

        try {
            out = new DataOutputStream(new DeflaterOutputStream(socket.getOutputStream(), true));
            in = new DataInputStream(new InflaterInputStream(socket.getInputStream()));
        } catch (IOException e) {
            try {
                socket.close();
            } catch (IOException closeException) {
                e.addSuppressed(closeException);
            }
            throw e;
        }

        readerThread = new Thread(this::readMessages, "Connection Inbound Message Reader");
        readerThread.setDaemon(true);
        open = true;
        readerThread.start();
    }

    /**
     * Reads message blocks until the connection closes and places the decoded
     * messages on the inbound queue.
     */
    private void readMessages() {
        try {
            while (open) {
                Serializable message = SerializationUtils.deserialize(readBlock(in), inputFilter);
                queueMessage(new Received<>(message, System.nanoTime()));
            }
        } catch (EOFException e) {
            // Socket closure does not finish the compressed stream.
        } catch (SocketException e) {
            if (open) {
                readerFailure = e;
            }
        } catch (IOException | ClassNotFoundException e) {
            if (open) {
                readerFailure = e instanceof IOException ioException
                        ? ioException : new IOException("Could not deserialize inbound message.", e);
            }
        } finally {
            open = false;
            try {
                socket.close();
            } catch (IOException e) {
                if (readerFailure == null) {
                    readerFailure = e;
                }
            }
        }
    }

    /**
     * Reads one message block, refusing a length outside the accepted range before
     * reading its content.
     *
     * @param input the stream to read from
     * @return the bytes of the serialized message
     * @throws IOException if reading fails or the length is not accepted
     */
    static byte[] readBlock(DataInputStream input) throws IOException {
        int length = input.readInt();
        if (length <= 0 || length > MAX_MESSAGE_BYTES) {
            throw new InvalidObjectException("Refused a message block of " + length + " bytes.");
        }
        byte[] block = new byte[length];
        input.readFully(block);
        return block;
    }

    /**
     * Adds an inbound message to the bounded queue, waiting while it is full.
     *
     * @param message message to queue, with its time of arrival
     * @throws IOException if waiting is interrupted
     */
    private void queueMessage(Received<Serializable> message) throws IOException {
        while (open) {
            try {
                if (receivedObjects.offer(message, 100, TimeUnit.MILLISECONDS)) {
                    return;
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IOException("Interrupted while queueing an inbound message.", e);
            }
        }
    }

    /**
     * Wraps an already connected socket in a message connection.
     *
     * @param socket connected socket
     * @param inputFilter filter applied to each received message
     * @return connection using the socket
     * @throws IOException if stream setup fails
     * @throws NullPointerException if {@code socket} or {@code inputFilter} is null
     * @throws IllegalArgumentException if the socket is not open and connected
     */
    public static Connection make(Socket socket, ObjectInputFilter inputFilter) throws IOException {
        Objects.requireNonNull(socket);
        return new Connection(socket, inputFilter, DEFAULT_QUEUED_MESSAGES);
    }

    /**
     * Connects to an address and creates a message connection.
     *
     * @param address remote socket address
     * @param inputFilter filter applied to each received message
     * @return connected message connection
     * @throws IOException if connecting or stream setup fails
     * @throws NullPointerException if {@code address} or {@code inputFilter} is null
     */
    public static Connection make(InetSocketAddress address, ObjectInputFilter inputFilter) throws IOException {
        return make(address, inputFilter, DEFAULT_QUEUED_MESSAGES);
    }

    /**
     * Connects to an address and creates a message connection with its own limit of waiting messages.
     *
     * @param address remote socket address
     * @param inputFilter filter applied to each received message
     * @param maxQueuedMessages how many received messages wait at most before reading pauses
     * @return connected message connection
     * @throws IOException if connecting or stream setup fails
     * @throws NullPointerException if {@code address} or {@code inputFilter} is null
     * @throws IllegalArgumentException if the limit is not positive
     */
    public static Connection make(InetSocketAddress address, ObjectInputFilter inputFilter, int maxQueuedMessages)
            throws IOException {
        Objects.requireNonNull(address);
        Objects.requireNonNull(inputFilter, "inputFilter");
        Socket socket = new Socket();
        try {
            socket.connect(address);
            return new Connection(socket, inputFilter, maxQueuedMessages);
        } catch (IOException | RuntimeException e) {
            try {
                socket.close();
            } catch (IOException closeException) {
                e.addSuppressed(closeException);
            }
            throw e;
        }
    }

    /**
     * Removes and returns all messages currently queued by the reader thread.
     *
     * @return messages available at the time of the call, in receive order
     */
    public List<Serializable> getReceivedObjects() {
        return takeReceived().stream().map(Received::message).toList();
    }

    /**
     * Removes and returns all messages currently queued by the reader thread, with their times of
     * arrival.
     *
     * @return messages available at the time of the call, in receive order
     */
    public List<Received<Serializable>> takeReceived() {
        List<Received<Serializable>> received = new ArrayList<>();
        receivedObjects.drainTo(received);
        return received;
    }

    /**
     * Waits for the next message.
     *
     * @return the next message
     * @throws IllegalStateException if the connection closes before another
     *                                message arrives or reading fails
     */
    public Serializable receiveObject() {
        return waitForObject(Long.MAX_VALUE).orElseThrow();
    }

    /**
     * Waits for the next message, but not longer than the given time.
     *
     * @param timeout the longest time to wait
     * @return the next message, or empty if none arrived in time
     * @throws NullPointerException if {@code timeout} is null
     * @throws IllegalArgumentException if {@code timeout} is negative
     * @throws IllegalStateException if the connection closes before another
     *                                message arrives or reading fails
     */
    public Optional<Serializable> receiveObject(Duration timeout) {
        Objects.requireNonNull(timeout, "timeout");
        if (timeout.isNegative()) {
            throw new IllegalArgumentException("The timeout must not be negative.");
        }
        long nanos;
        try {
            nanos = timeout.toNanos();
        } catch (ArithmeticException e) {
            nanos = Long.MAX_VALUE;
        }
        return waitForObject(nanos);
    }

    /**
     * Waits for the next message.
     *
     * @param timeoutNanos the longest time to wait, in nanoseconds; {@link Long#MAX_VALUE} waits
     *                     until a message arrives or the connection closes
     * @return the next message, or empty if none arrived in time
     * @throws IllegalStateException if the connection closes before another
     *                                message arrives or reading fails
     */
    private Optional<Serializable> waitForObject(long timeoutNanos) {
        long start = System.nanoTime();
        while (true) {
            try {
                long waited = System.nanoTime() - start;
                if (timeoutNanos != Long.MAX_VALUE && waited >= timeoutNanos) {
                    return Optional.ofNullable(receivedObjects.poll()).map(Received::message);
                }
                long pollNanos = timeoutNanos == Long.MAX_VALUE
                        ? TimeUnit.MILLISECONDS.toNanos(100)
                        : Math.min(TimeUnit.MILLISECONDS.toNanos(100), timeoutNanos - waited);
                Received<Serializable> received = receivedObjects.poll(pollNanos, TimeUnit.NANOSECONDS);
                if (received != null) {
                    return Optional.of(received.message());
                }
                if (!open) {
                    if (readerFailure != null) {
                        throw new IllegalStateException("Failed to read from connection.", readerFailure);
                    }
                    throw new IllegalStateException("Connection closed before a message arrived.");
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Interrupted while waiting for a message.", e);
            }
        }
    }

    /**
     * Sends one serializable object over the connection as its own block.
     *
     * <p>If writing fails, the socket stream may hold a partially written
     * block, so the connection is closed before the failure is rethrown.
     *
     * @param object message to send
     * @throws IOException if serializing or writing to the socket fails
     * @throws NullPointerException if {@code object} is null
     * @throws IllegalStateException if the connection is closed
     */
    public synchronized void sendObject(Serializable object) throws IOException {
        Objects.requireNonNull(object, "object");
        if (!open) {
            throw new IllegalStateException("Connection is not open");
        }
        byte[] block = SerializationUtils.serialize(object);
        if (block.length > MAX_MESSAGE_BYTES) {
            throw new InvalidObjectException("The message is longer than " + MAX_MESSAGE_BYTES + " bytes.");
        }
        try {
            out.writeInt(block.length);
            out.write(block);
            out.flush();
        } catch (IOException | RuntimeException e) {
            closeAfterSendFailure(e);
            throw e;
        }
    }

    /**
     * Closes the connection after a failed send, attaching any close failure
     * to the original exception.
     *
     * @param failure exception that interrupted the send
     */
    private void closeAfterSendFailure(Exception failure) {
        try {
            close();
        } catch (IllegalStateException closeFailure) {
            failure.addSuppressed(closeFailure);
        }
    }

    /**
     * Indicates whether the socket connection is still open.
     *
     * @return {@code true} while the connection remains open
     */
    public boolean isOpen() {
        return open;
    }

    /**
     * Returns an unexpected reader failure, or {@code null} if none occurred.
     *
     * @return recorded reader failure, if any
     */
    public IOException getReaderFailure() {
        return readerFailure;
    }

    /**
     * Closes the socket and waits for the inbound reader thread to finish.
     *
     * @throws IllegalStateException if closing fails or the caller is
     * interrupted while waiting
     */
    @Override
    public void close() {
        open = false;
        IllegalStateException closeFailure = null;
        try {
            socket.close();
        } catch (IOException e) {
            closeFailure = new IllegalStateException("Could not close connection socket.", e);
        }
        if (Thread.currentThread() != readerThread) {
            try {
                readerThread.join();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                IllegalStateException interrupted =
                        new IllegalStateException("Interrupted while closing connection.", e);
                if (closeFailure != null) {
                    interrupted.addSuppressed(closeFailure);
                }
                throw interrupted;
            }
        }
        if (closeFailure != null) {
            throw closeFailure;
        }
    }
}
