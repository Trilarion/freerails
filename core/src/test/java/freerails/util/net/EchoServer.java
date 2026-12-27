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

import freerails.network.NetworkLimits;

import java.util.Objects;
import java.io.IOException;
import java.io.Serializable;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.Collection;
import java.util.LinkedList;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;

/**
 * Provides test support for echo server.
 */
public class EchoServer {

    private static final long UPDATE_DURATION = 10; // not more than every 50 ms
    private volatile boolean running = false;
    private ServerSocketAcceptor serverSocketAcceptor;
    private final BlockingQueue<Socket> newlyConnectedSockets = new LinkedBlockingQueue<>();
    private final Collection<Connection> activeConnections = new LinkedList<>();
    private CountDownLatch signal;

    /**
     * Returns the local port.
     * @return the local port.
     */
    public int getLocalPort() {
        if (!running) {
            throw new IllegalStateException("Server not running");
        }
        return serverSocketAcceptor.getLocalPort();
    }

    /**
     * Performs start running.
     * @param address the address to use in the test.
     * @throws IOException if the start running operation fails.
     */
    public void startRunning(InetSocketAddress address) throws IOException {
        Objects.requireNonNull(address);

        if (running) {
            throw new IllegalStateException("Already running.");
        }

        // setup a new ServerSocketAcceptor, which will start listening to new connections immediately
        serverSocketAcceptor = new ServerSocketAcceptor(address, newlyConnectedSockets,
                Throwable::printStackTrace);

        Thread thread = new Thread(() -> {
            running = true;
            signal.countDown();
            // the server loop
            while (running) {
                long startTime = System.currentTimeMillis();
                // check for new connections
                for (Socket socket: newlyConnectedSockets) {
                    newlyConnectedSockets.remove(socket);
                    Connection newConnection;
                    try {
                        newConnection = Connection.make(socket, NetworkLimits.MESSAGE_FILTER);
                    } catch (IOException e) {
                        throw new RuntimeException(e);
                    }
                    activeConnections.add(newConnection);
                }

                // remove all closed connections
                activeConnections.removeIf(connection -> !connection.isOpen());

                // read from all
                Collection<Serializable> messages = new LinkedList<>();
                for (Connection connection: activeConnections) {
                    messages.addAll(connection.getReceivedObjects());
                }

                // send to all
                for (Serializable message: messages) {
                    for (Connection connection: activeConnections) {
                        try {
                            connection.sendObject(message);
                        } catch (IOException e) {
                            throw new RuntimeException(e);
                        }
                    }
                }

                // sleep for the rest of the interval
                try {
                    Thread.sleep(Long.max(UPDATE_DURATION - (System.currentTimeMillis() - startTime), 0));
                } catch (InterruptedException ignored) {}
            }
            // close all still open connections
            for (Connection connection: activeConnections) {
                try {
                    connection.close();
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            }
            // signal that we have done everything and will finish now
            signal.countDown();
        }, "Server");

        signal = new CountDownLatch(1);
        thread.start();

        // wait until the thread is running
        try {
            signal.await();
        } catch (InterruptedException e) {
            // unexpected
            throw new RuntimeException(e);
        }
    }

    /**
     * Indicates whether running.
     * @return whether running.
     */
    public boolean isRunning() {
        return running;
    }

    /**
     * Performs stop running.
     */
    public void stopRunning() {
        if (!running) {
            return;
        }

        serverSocketAcceptor.close();
        signal = new CountDownLatch(1);
        running = false;

        // wait until the thread is running
        try {
            signal.await();
        } catch (InterruptedException e) {
            // unexpected
            throw new RuntimeException(e);
        }
    }

    /**
     * Returns the number active connections.
     * @return the number active connections.
     */
    public int getNumberActiveConnections() {
        return activeConnections.size();
    }

}
