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

import freerails.server.GameServer;
import freerails.io.scenario.ClasspathScenarioSource;
import freerails.server.InMemorySavedGameStore;
import freerails.server.ServerHost;
import freerails.server.simulation.StandardSimulation;
import junit.framework.TestCase;

import java.net.InetAddress;
import java.net.InetSocketAddress;

/**
 * Test cases that use the {@link GameServer} <b>and</b> connect over the Internet
 * should extend this class. Clients can connect to the server, but it is not updated on its
 * own: the tests call {@link GameServer#update()} themselves.
 */
public abstract class AbstractFreerailsServerTestCase extends TestCase {

    private static final int PORT = 13856;
    public GameServer server;
    private ServerHost host;

    /**
     * Initializes the fixture before each test.
     * @throws Exception if the set up operation fails.
     */
    @Override
    protected synchronized void setUp() throws Exception {
        super.setUp();

        server = new GameServer(new ClasspathScenarioSource(), new InMemorySavedGameStore(), new StandardSimulation(),
                hostToken());
        host = new ServerHost(server);
        host.listen(new InetSocketAddress(InetAddress.getLoopbackAddress(), PORT));
    }

    /**
     * Releases resources after each test.
     * @throws Exception if the tear down operation fails.
     */
    @Override
    protected synchronized void tearDown() throws Exception {
        super.tearDown();
        host.close();
    }

    /**
     * Returns the host token of the server.
     * @return the token that makes a user the host, or {@code null} for none.
     */
    protected String hostToken() {
        return null;
    }

    /**
     * Returns port.
     * @return the result of get port.
     */
    public int getPort() {
        return PORT;
    }

    /**
     * Returns ip address.
     * @return the result of get ip address.
     */
    public String getIpAddress() {
        return "127.0.0.1";
    }
}