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
import org.junit.jupiter.api.Test;


import java.io.IOException;
import java.io.Serializable;
import java.net.InetAddress;
import java.net.InetSocketAddress;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests echo server behavior.
 */
public class EchoServerTest {

    /**
     * Tests it behavior.
     * @throws IOException if the test it operation fails.
     */
    @Test
    public void testIt() throws IOException {

        InetSocketAddress address = new InetSocketAddress(InetAddress.getLoopbackAddress(), 0);
        EchoServer server = new EchoServer();
        server.startRunning(address);
        assertTrue(server.isRunning());
        address = new InetSocketAddress(InetAddress.getLoopbackAddress(), server.getLocalPort());
        Connection c = Connection.make(address, NetworkLimits.MESSAGE_FILTER);
        assertTrue(c.isOpen());

        // Connections exchange no header, so the server may register this one a little later.
        awaitActiveConnections(server, 1);

        String word = "ping";
        c.sendObject(word);
        Serializable object = c.receiveObject();
        assertEquals(word, object);

        c.close();
        assertFalse(c.isOpen());
        awaitActiveConnections(server, 0);


        server.stopRunning();
        assertFalse(server.isRunning());
    }

    /**
     * Performs await active connections.
     * @param server the server to use in the test.
     * @param expected the expected value.
     */
    private static void awaitActiveConnections(EchoServer server, int expected) {
        long deadline = System.currentTimeMillis() + 2_000;
        while (server.getNumberActiveConnections() != expected
                && System.currentTimeMillis() < deadline) {
            try {
                Thread.sleep(10);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new AssertionError(e);
            }
        }
        assertEquals(expected, server.getNumberActiveConnections());
    }

}
