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

import org.junit.jupiter.api.Test;


import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Tests server socket acceptor behavior.
 */
public class ServerSocketAcceptorTest {

    /** Fails the accept thread if an acceptor reports a failure that no test expects. */
    private static final Consumer<IOException> NO_FAILURE = failure -> {
        throw new AssertionError(failure);
    };

    /**
     * Tests it behavior.
     * @throws IOException if the test it operation fails.
     */
    @Test
    public void testIt() throws IOException {
        // the connected sockets on the server side
        BlockingQueue<Socket> sockets = new LinkedBlockingQueue<>(2);

        // a new ServerSocketAcceptor
        InetSocketAddress address = new InetSocketAddress(InetAddress.getLoopbackAddress(), 0);
        ServerSocketAcceptor acceptor = new ServerSocketAcceptor(address, sockets, NO_FAILURE);
        assertTrue(acceptor.isOpen());

        // the address for connection sockets on the client side
        address = new InetSocketAddress(InetAddress.getLoopbackAddress(), acceptor.getLocalPort());
        Socket s1 = new Socket(address.getAddress(), address.getPort());
        Socket s2 = new Socket(address.getAddress(), address.getPort());

        try {
            long deadline = System.currentTimeMillis() + 2_000;
            while (sockets.size() < 2 && System.currentTimeMillis() < deadline) {
                Thread.sleep(10);
            }
            assertEquals(2, sockets.size());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError(e);
        } finally {
            acceptor.close();
            s1.close();
            s2.close();
            for (Socket accepted : sockets) {
                accepted.close();
            }
        }
        assertFalse(acceptor.isOpen());
    }

    /**
     * Tests full queue closes excess connection without stopping acceptor behavior.
     * @throws IOException if the test full queue closes excess connection without stopping acceptor operation fails.
     */
    @Test
    public void testFullQueueClosesExcessConnectionWithoutStoppingAcceptor() throws IOException {
        BlockingQueue<Socket> sockets = new LinkedBlockingQueue<>(1);
        InetSocketAddress address = new InetSocketAddress(InetAddress.getLoopbackAddress(), 0);
        ServerSocketAcceptor acceptor = new ServerSocketAcceptor(address, sockets, NO_FAILURE);
        Socket firstClient = new Socket(InetAddress.getLoopbackAddress(), acceptor.getLocalPort());
        Socket secondClient = new Socket(InetAddress.getLoopbackAddress(), acceptor.getLocalPort());
        secondClient.setSoTimeout(2_000);

        try {
            assertEquals(-1,
                    secondClient.getInputStream().read(), "Excess accepted sockets should be closed.");
            assertTrue(acceptor.isOpen(), "Queue saturation must not stop accepting.");
            assertEquals(1, sockets.size());
        } finally {
            acceptor.close();
            firstClient.close();
            secondClient.close();
            for (Socket accepted : sockets) {
                accepted.close();
            }
        }
    }

    /**
     * Tests that an interrupted close reports the interruption and restores the interrupt status.
     * @throws IOException if the test cannot open the server socket.
     */
    @Test
    public void testCloseInterruptedRestoresInterruptStatus() throws IOException {
        InetSocketAddress address = new InetSocketAddress(InetAddress.getLoopbackAddress(), 0);
        ServerSocketAcceptor acceptor = new ServerSocketAcceptor(address, new LinkedBlockingQueue<>(), NO_FAILURE);

        Thread.currentThread().interrupt();
        try {
            try {
                acceptor.close();
                fail("Expected close to report interruption.");
            } catch (IllegalStateException e) {
                assertTrue(e.getCause() instanceof InterruptedException);
            }
            assertTrue(Thread.currentThread().isInterrupted());
        } finally {
            Thread.interrupted();
            acceptor.close();
        }
    }

    /**
     * Tests that an error while accepting is reported and closes the listener.
     */
    @Test
    public void testReportsAnAcceptFailure() throws Exception {
        IOException error = new IOException("accept failed");
        ServerSocket serverSocket = new ServerSocket(0) {
            @Override
            public Socket accept() throws IOException {
                throw error;
            }
        };
        BlockingQueue<IOException> failures = new LinkedBlockingQueue<>();
        ServerSocketAcceptor acceptor = new ServerSocketAcceptor(serverSocket, new LinkedBlockingQueue<>(),
                failures::add);
        assertSame(error, failures.poll(5, TimeUnit.SECONDS));
        assertFalse(acceptor.isOpen());
        assertTrue(serverSocket.isClosed());
        acceptor.close();
    }

    /**
     * Tests that closing the acceptor is not reported as a failure.
     */
    @Test
    public void testClosingIsNoFailure() throws Exception {
        BlockingQueue<IOException> failures = new LinkedBlockingQueue<>();
        ServerSocketAcceptor acceptor = new ServerSocketAcceptor(
                new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), new LinkedBlockingQueue<>(), failures::add);
        acceptor.close();
        assertTrue(failures.isEmpty());
    }
}
