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
import freerails.util.net.ServerSocketAcceptor;
import org.tinylog.Logger;
import org.tinylog.TaggedLogger;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.Objects;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * Runs a {@link GameServer}: updates it at a fixed interval and lets clients connect to it over
 * the network. Each accepted socket is handed to the server on its own virtual thread, so a client
 * that is slow to log on does not keep others from joining. The threads are daemon threads.
 */
public final class ServerHost implements AutoCloseable {

    /** The time between the starts of two server updates, in milliseconds. */
    public static final long UPDATE_INTERVAL_MILLIS = 50;

    /** How long closing waits for an update that runs, which may be saving a game, in milliseconds. */
    private static final long CLOSE_TIMEOUT_MILLIS = 5000;

    private static final TaggedLogger logger = Logger.tag("ServerHost");
    private final GameServer server;
    private final BlockingQueue<Socket> sockets = new LinkedBlockingQueue<>();
    private final CountDownLatch closing = new CountDownLatch(1);
    private Thread updater;
    private Thread dispatcher;
    private ServerSocketAcceptor acceptor;
    private InetSocketAddress listeningAddress;

    /**
     * Creates a host for a server. It does nothing until it is started or listens.
     *
     * @param server the server to run
     */
    public ServerHost(GameServer server) {
        this.server = Objects.requireNonNull(server, "server");
    }

    /**
     * Starts updating the server every {@link #UPDATE_INTERVAL_MILLIS}, if it is not updated yet.
     *
     * @throws IllegalStateException if the host is closed
     */
    public synchronized void startUpdates() {
        requireNotClosed();
        if (updater == null) {
            updater = startDaemon(this::runUpdates, "Game Server");
        }
    }

    /**
     * Listens for clients on an address, replacing the address listened on before. Listening
     * again on the same address with the socket still open changes nothing.
     *
     * @param address the address to listen on; port zero chooses an available port
     * @return the port actually bound
     * @throws IOException if the server socket cannot be opened
     * @throws IllegalStateException if the host is closed
     */
    public synchronized int listen(InetSocketAddress address) throws IOException {
        Objects.requireNonNull(address, "address");
        requireNotClosed();
        if (acceptor != null && address.equals(listeningAddress) && acceptor.isOpen()) {
            return acceptor.getLocalPort();
        }
        if (acceptor != null) {
            acceptor.close();
        }
        acceptor = new ServerSocketAcceptor(address, sockets, failure ->
                logger.error(failure, "The server stopped accepting connections because of an error."));
        listeningAddress = address;
        if (dispatcher == null) {
            dispatcher = startDaemon(this::dispatchConnections, "Server Connection Dispatcher");
        }
        int port = acceptor.getLocalPort();
        logger.info("Server started on port " + port + ".");
        return port;
    }

    /**
     * Stops listening, ends the updates, and disconnects all clients. An update that runs is
     * finished first, so a game that is being saved is saved completely; only an update that takes
     * longer than {@link #CLOSE_TIMEOUT_MILLIS} is interrupted. The host cannot be used again.
     */
    @Override
    public synchronized void close() {
        closing.countDown();
        if (acceptor != null) {
            acceptor.close();
            acceptor = null;
            listeningAddress = null;
        }
        if (dispatcher != null) {
            dispatcher.interrupt();
            dispatcher = null;
        }
        if (updater != null && !awaitLastUpdate(updater)) {
            // It holds the server's lock, so the clients cannot be disconnected in an orderly way.
            updater.interrupt();
            return;
        }
        updater = null;
        server.close();
    }

    /**
     * Waits for the thread of the updates to end, unless it is the calling one.
     *
     * @param thread the thread of the updates
     * @return whether it ended in time
     */
    private static boolean awaitLastUpdate(Thread thread) {
        if (thread == Thread.currentThread()) {
            return true;
        }
        try {
            thread.join(CLOSE_TIMEOUT_MILLIS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        if (thread.isAlive()) {
            logger.warn("The last update of the server did not end in time; interrupting it.");
            return false;
        }
        return true;
    }

    private void requireNotClosed() {
        if (closing.getCount() == 0) {
            throw new IllegalStateException("The server host is closed.");
        }
    }

    /**
     * Starts a daemon thread.
     *
     * @param task what the thread does
     * @param name the name of the thread
     * @return the started thread
     */
    private static Thread startDaemon(Runnable task, String name) {
        Thread thread = new Thread(task, name);
        thread.setDaemon(true);
        thread.start();
        return thread;
    }

    /**
     * Updates the server at the update interval until the host is closed.
     */
    private void runUpdates() {
        try {
            long wait = 0;
            while (!closing.await(wait, TimeUnit.MILLISECONDS)) {
                long startTime = System.currentTimeMillis();
                server.update();
                long elapsed = System.currentTimeMillis() - startTime;
                wait = Math.max(0, UPDATE_INTERVAL_MILLIS - elapsed);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Hands each accepted socket to the server on its own virtual thread, until the thread is
     * interrupted.
     */
    private void dispatchConnections() {
        while (!Thread.currentThread().isInterrupted()) {
            try {
                Socket socket = sockets.take();
                Thread.ofVirtual().name("Client Log-on").start(() -> addConnection(socket));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    /**
     * Hands an accepted socket to the server, which logs the client on.
     *
     * @param socket the accepted socket
     */
    private void addConnection(Socket socket) {
        try {
            server.addConnection(ConnectionToClient.accept(socket));
        } catch (IOException e) {
            logger.warn(e, "Could not establish an accepted client connection.");
        } catch (RuntimeException e) {
            logger.error(e, "Could not add an accepted client connection.");
        }
    }
}
