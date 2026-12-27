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


import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Objects;
import java.util.concurrent.BlockingQueue;
import java.util.function.Consumer;

/**
 * Accepts incoming sockets and offers them to a caller-provided queue.
 */
public class ServerSocketAcceptor implements AutoCloseable {

    private final ServerSocket serverSocket;
    private final BlockingQueue<Socket> sockets;
    private final Thread acceptThread;
    private volatile boolean open;
    private final Consumer<IOException> onFailure;

    /**
     * Opens a listening socket and begins accepting connections into a queue.
     *
     * @param address local address to bind
     * @param sockets queue receiving accepted sockets
     * @param onFailure told, on the accept thread, when accepting ends without {@link #close()}
     * @throws IOException if the server socket cannot be opened
     * @throws NullPointerException if an argument is null
     */
    public ServerSocketAcceptor(InetSocketAddress address, BlockingQueue<Socket> sockets,
                                Consumer<IOException> onFailure) throws IOException {
        this(new ServerSocket(address.getPort(), 0, address.getAddress()), sockets, onFailure);
    }

    /**
     * Begins accepting connections of an open listening socket into a queue.
     *
     * @param serverSocket the listening socket, which this acceptor closes
     * @param sockets queue receiving accepted sockets
     * @param onFailure told, on the accept thread, when accepting ends without {@link #close()}
     */
    ServerSocketAcceptor(ServerSocket serverSocket, BlockingQueue<Socket> sockets, Consumer<IOException> onFailure) {
        this.serverSocket = Objects.requireNonNull(serverSocket);
        this.sockets = Objects.requireNonNull(sockets);
        this.onFailure = Objects.requireNonNull(onFailure);
        open = true;
        acceptThread = new Thread(this::acceptConnections, "Server Connection Acceptor");
        acceptThread.setDaemon(true);
        acceptThread.start();
    }

    /**
     * Accepts sockets while the listener remains open and queues each one. Reports a failure once the
     * listening socket is closed.
     */
    private void acceptConnections() {
        IOException failure = null;
        try {
            while (open) {
                Socket socket = serverSocket.accept();
                if (!sockets.offer(socket)) {
                    socket.close();
                }
            }
        } catch (IOException e) {
            if (open) {
                failure = e;
            }
        } finally {
            open = false;
            if (!serverSocket.isClosed()) {
                try {
                    serverSocket.close();
                } catch (IOException e) {
                    if (failure == null) {
                        failure = e;
                    } else {
                        failure.addSuppressed(e);
                    }
                }
            }
            if (failure != null) {
                onFailure.accept(failure);
            }
        }
    }

    /**
     * Returns the local port assigned to the listening socket.
     *
     * @return listening port
     */
    public int getLocalPort() {
        return serverSocket.getLocalPort();
    }

    /**
     * Indicates whether the listener is still open.
     *
     * @return {@code true} if it has not been closed
     */
    public boolean isOpen() {
        return open;
    }

    /**
     * Closes the listening socket and waits for the accept thread to finish.
     *
     * @throws IllegalStateException if closing fails or the caller is
     * interrupted while waiting
     */
    @Override
    public void close() {
        open = false;
        IllegalStateException closeFailure = null;
        try {
            serverSocket.close();
        } catch (IOException e) {
            closeFailure = new IllegalStateException("Could not close server socket.", e);
        }
        try {
            acceptThread.join();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            IllegalStateException interruptedFailure =
                    new IllegalStateException("Interrupted while closing server socket.", e);
            if (closeFailure == null) {
                closeFailure = interruptedFailure;
            } else {
                closeFailure.addSuppressed(interruptedFailure);
            }
        }
        if (closeFailure != null) {
            throw closeFailure;
        }
    }
}
