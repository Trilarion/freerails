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
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

/**
 * Runs a {@link GameServer}: updates it at a fixed interval and lets clients connect to it over
 * the network. Each accepted socket is handed to the server on its own virtual thread, so a client
 * that is slow to log on does not keep others from joining. The threads are daemon threads.
 */
public final class ServerHost implements AutoCloseable {

    /** The time between the starts of two server updates, in milliseconds. */
    public static final long UPDATE_INTERVAL_MILLIS = 50;

    private static final TaggedLogger logger = Logger.tag("ServerHost");
    private final GameServer server;
    private final BlockingQueue<Socket> sockets = new LinkedBlockingQueue<>();
    private final List<Thread> threads = new ArrayList<>();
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
     */
    public synchronized void startUpdates() {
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
     */
    public synchronized int listen(InetSocketAddress address) throws IOException {
        Objects.requireNonNull(address, "address");
        if (acceptor != null && address.equals(listeningAddress) && acceptor.isOpen()) {
            return acceptor.getLocalPort();
        }
        if (acceptor != null) {
            acceptor.close();
        }
        acceptor = new ServerSocketAcceptor(address, sockets);
        listeningAddress = address;
        if (dispatcher == null) {
            dispatcher = startDaemon(this::dispatchConnections, "Server Connection Dispatcher");
        }
        int port = acceptor.getLocalPort();
        logger.info("Server started on port " + port + ".");
        return port;
    }

    /**
     * Stops listening and stops the update and dispatch threads. Clients that are connected stay
     * connected.
     */
    @Override
    public synchronized void close() {
        if (acceptor != null) {
            acceptor.close();
            acceptor = null;
            listeningAddress = null;
        }
        for (Thread thread : threads) {
            thread.interrupt();
        }
        threads.clear();
        updater = null;
        dispatcher = null;
    }

    /**
     * Starts a daemon thread.
     *
     * @param task what the thread does
     * @param name the name of the thread
     * @return the started thread
     */
    private Thread startDaemon(Runnable task, String name) {
        Thread thread = new Thread(task, name);
        thread.setDaemon(true);
        thread.start();
        threads.add(thread);
        return thread;
    }

    /**
     * Updates the server at the update interval until the thread is interrupted.
     */
    private void runUpdates() {
        while (!Thread.currentThread().isInterrupted()) {
            long startTime = System.currentTimeMillis();
            server.update();
            long elapsed = System.currentTimeMillis() - startTime;
            if (elapsed < UPDATE_INTERVAL_MILLIS) {
                try {
                    Thread.sleep(UPDATE_INTERVAL_MILLIS - elapsed);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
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
