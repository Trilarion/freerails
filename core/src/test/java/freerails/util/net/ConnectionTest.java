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
import freerails.network.LogOnRequest;
import freerails.model.player.Player;
import freerails.model.track.TrackConfiguration;
import freerails.model.track.TrackPiece;
import freerails.model.world.World;
import freerails.move.CompositeMove;
import freerails.move.map.RequireTrackConnectionMove;
import freerails.move.map.ChangeTrackPieceMove;
import freerails.util.geometry.IntPoint2D;
import freerails.util.TestUtils;
import freerails.model.WorldGenerator;
import org.junit.jupiter.api.Test;


import java.io.DataOutputStream;
import java.io.InvalidObjectException;
import java.io.NotSerializableException;
import java.io.Serializable;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.zip.DeflaterOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Tests connection behavior.
 */
public class ConnectionTest {

    /**
     * Tests allowed protocol messages round trip behavior.
     * @throws Exception if the test allowed protocol messages round trip operation fails.
     */
    @Test
    public void testAllowedProtocolMessagesRoundTrip() throws Exception {
        EchoServer server = new EchoServer();
        server.startRunning(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0));
        Connection client = Connection.make(new InetSocketAddress(
                InetAddress.getLoopbackAddress(), server.getLocalPort()), NetworkLimits.MESSAGE_FILTER);

        try {
            client.sendObject("ping");
            assertEquals("ping", client.receiveObject());
            LogOnRequest request = new LogOnRequest("player", "secret");
            client.sendObject(request);
            assertEquals(request, client.receiveObject());
        } finally {
            client.close();
            server.stopRunning();
        }
    }

    /**
     * Tests that a timed receive returns nothing when no message arrives in time and the message
     * when one arrives.
     * @throws Exception if the connection fails.
     */
    @Test
    public void testTimedReceive() throws Exception {
        EchoServer server = new EchoServer();
        server.startRunning(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0));
        Connection client = Connection.make(new InetSocketAddress(
                InetAddress.getLoopbackAddress(), server.getLocalPort()), NetworkLimits.MESSAGE_FILTER);

        try {
            assertTrue(client.receiveObject(Duration.ofMillis(50)).isEmpty());
            client.sendObject("ping");
            assertEquals(Optional.of("ping"), client.receiveObject(Duration.ofSeconds(5)));
            TestUtils.assertThrows(IllegalArgumentException.class, () -> client.receiveObject(Duration.ofMillis(-1)));
        } finally {
            client.close();
            server.stopRunning();
        }
    }

    /**
     * Tests inbound queue backpressures when messages are not consumed behavior.
     * @throws Exception if the test inbound queue backpressures when messages are not consumed operation fails.
     */
    @Test
    public void testInboundQueueBackpressuresWhenMessagesAreNotConsumed() throws Exception {
        try (ServerSocket listener = new ServerSocket(0, 0, InetAddress.getLoopbackAddress())) {
            ExecutorService executor = Executors.newSingleThreadExecutor();
            Future<Connection> serverConnectionFuture = executor.submit(() ->
                    Connection.make(listener.accept(), NetworkLimits.MESSAGE_FILTER));
            Connection client = Connection.make(new InetSocketAddress(
                    InetAddress.getLoopbackAddress(), listener.getLocalPort()), NetworkLimits.MESSAGE_FILTER);
            Connection serverConnection = serverConnectionFuture.get(2, TimeUnit.SECONDS);

            try {
                int messageCount = 100;
                for (int i = 0; i < messageCount; i++) {
                    client.sendObject(i);
                }

                for (int i = 0; i < messageCount; i++) {
                    assertEquals(i, serverConnection.receiveObject());
                }

                assertTrue(serverConnection.isOpen());
                assertNull(serverConnection.getReaderFailure());
            } finally {
                client.close();
                serverConnection.close();
                executor.shutdownNow();
            }
        }
    }

    /**
     * Tests that a message has the time it arrived, not the time it was taken.
     * @throws Exception if the test fails.
     */
    @Test
    public void testReceivedMessagesHaveTheirTimeOfArrival() throws Exception {
        try (ServerSocket listener = new ServerSocket(0, 0, InetAddress.getLoopbackAddress());
             ExecutorService executor = Executors.newSingleThreadExecutor()) {
            Future<Connection> accepted = executor.submit(() ->
                    Connection.make(listener.accept(), NetworkLimits.MESSAGE_FILTER));
            try (Connection sender = Connection.make(new InetSocketAddress(
                    InetAddress.getLoopbackAddress(), listener.getLocalPort()), NetworkLimits.MESSAGE_FILTER);
                 Connection receiver = accepted.get(2, TimeUnit.SECONDS)) {
                long before = System.nanoTime();
                sender.sendObject("message");
                sender.close();
                // The reader closes the connection after it has queued the message.
                awaitConnectionClose(receiver);
                long closed = System.nanoTime();
                Thread.sleep(20);

                List<Received<Serializable>> received = receiver.takeReceived();
                assertEquals(1, received.size());
                assertEquals("message", received.getFirst().message());
                assertTrue(received.getFirst().arrivedNanos() - before >= 0);
                assertTrue(closed - received.getFirst().arrivedNanos() >= 0);
                assertTrue(received.getFirst().ageMillis(System.nanoTime()) >= 20);
            }
        }
    }

    /**
     * Tests that resending a mutated object delivers its current state as a new
     * object, because each message is serialized by its own stream.
     * @throws Exception if the test fails.
     */
    @Test
    public void testResentMutatedObjectArrivesWithCurrentState() throws Exception {
        try (ServerSocket listener = new ServerSocket(0, 0, InetAddress.getLoopbackAddress())) {
            ExecutorService executor = Executors.newSingleThreadExecutor();
            Future<Connection> serverConnectionFuture = executor.submit(() ->
                    Connection.make(listener.accept(), NetworkLimits.MESSAGE_FILTER));
            Connection client = Connection.make(new InetSocketAddress(
                    InetAddress.getLoopbackAddress(), listener.getLocalPort()), NetworkLimits.MESSAGE_FILTER);
            Connection serverConnection = serverConnectionFuture.get(2, TimeUnit.SECONDS);

            try {
                ArrayList<String> message = new ArrayList<>(List.of("first"));
                client.sendObject(message);
                message.add("second");
                client.sendObject(message);

                Serializable firstReceived = serverConnection.receiveObject();
                Serializable secondReceived = serverConnection.receiveObject();
                assertEquals(List.of("first"), firstReceived);
                assertEquals(List.of("first", "second"), secondReceived);
                assertNotSame(firstReceived, secondReceived);
            } finally {
                client.close();
                serverConnection.close();
                executor.shutdownNow();
            }
        }
    }

    /**
     * Tests that a message that cannot be serialized fails before anything is
     * written, so the connection stays usable.
     * @throws Exception if the test fails.
     */
    @Test
    public void testUnserializableMessageLeavesConnectionOpen() throws Exception {
        EchoServer server = new EchoServer();
        server.startRunning(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0));
        Connection client = Connection.make(new InetSocketAddress(
                InetAddress.getLoopbackAddress(), server.getLocalPort()), NetworkLimits.MESSAGE_FILTER);

        try {
            ArrayList<Object> notSerializable = new ArrayList<>(List.of(new Object()));
            try {
                client.sendObject(notSerializable);
                fail("Sending a non-serializable element should fail.");
            } catch (NotSerializableException expected) {
                // expected
            }
            assertTrue(client.isOpen());
            client.sendObject("ping");
            assertEquals("ping", client.receiveObject());
        } finally {
            client.close();
            server.stopRunning();
        }
    }

    /**
     * Tests that the deserialization limits apply to each message, so messages
     * that together exceed them keep the connection open.
     * @throws Exception if the test fails.
     */
    @Test
    public void testLimitsApplyToEachMessage() throws Exception {
        try (ServerSocket listener = new ServerSocket(0, 0, InetAddress.getLoopbackAddress())) {
            ExecutorService executor = Executors.newSingleThreadExecutor();
            Future<Connection> serverConnectionFuture = executor.submit(() ->
                    Connection.make(listener.accept(), NetworkLimits.MESSAGE_FILTER));
            Connection client = Connection.make(new InetSocketAddress(
                    InetAddress.getLoopbackAddress(), listener.getLocalPort()), NetworkLimits.MESSAGE_FILTER);
            Connection serverConnection = serverConnectionFuture.get(2, TimeUnit.SECONDS);

            try {
                // Ten messages of 150,000 references each: 1,500,000 in total, over the
                // limit of 1,000,000 that each message must stay under.
                ArrayList<String> message = strings(150_000);
                for (int i = 0; i < 10; i++) {
                    client.sendObject(message);
                    assertEquals(message.size(), ((List<?>) serverConnection.receiveObject()).size());
                }
                assertTrue(serverConnection.isOpen());
                assertNull(serverConnection.getReaderFailure());
            } finally {
                client.close();
                serverConnection.close();
                executor.shutdownNow();
            }
        }
    }

    /**
     * Tests that a single message over the reference limit is refused.
     * @throws Exception if the test fails.
     */
    @Test
    public void testMessageOverReferenceLimitIsRefused() throws Exception {
        try (ServerSocket listener = new ServerSocket(0, 0, InetAddress.getLoopbackAddress())) {
            ExecutorService executor = Executors.newSingleThreadExecutor();
            Future<Connection> serverConnectionFuture = executor.submit(() ->
                    Connection.make(listener.accept(), NetworkLimits.MESSAGE_FILTER));
            Connection client = Connection.make(new InetSocketAddress(
                    InetAddress.getLoopbackAddress(), listener.getLocalPort()), NetworkLimits.MESSAGE_FILTER);
            Connection serverConnection = serverConnectionFuture.get(2, TimeUnit.SECONDS);

            try {
                client.sendObject(strings(1_100_000));
                awaitConnectionClose(serverConnection);
                assertNotNull(serverConnection.getReaderFailure());
            } finally {
                client.close();
                serverConnection.close();
                executor.shutdownNow();
            }
        }
    }

    /**
     * Tests that a block length outside the accepted range is refused before the
     * block is read.
     * @throws Exception if the test fails.
     */
    @Test
    public void testInvalidBlockLengthIsRefused() throws Exception {
        for (int length : new int[]{-1, 0, Connection.MAX_MESSAGE_BYTES + 1}) {
            try (ServerSocket listener = new ServerSocket(0, 0, InetAddress.getLoopbackAddress())) {
                ExecutorService executor = Executors.newSingleThreadExecutor();
                Future<Connection> serverConnectionFuture = executor.submit(() ->
                        Connection.make(listener.accept(), NetworkLimits.MESSAGE_FILTER));
                try (Socket raw = new Socket(InetAddress.getLoopbackAddress(), listener.getLocalPort())) {
                    try (Connection serverConnection = serverConnectionFuture.get(2, TimeUnit.SECONDS)) {
                        DataOutputStream out = new DataOutputStream(
                                new DeflaterOutputStream(raw.getOutputStream(), true));
                        out.writeInt(length);
                        out.flush();

                        awaitConnectionClose(serverConnection);
                        assertTrue(serverConnection.getReaderFailure() instanceof InvalidObjectException,
                                "Length " + length);
                    }
                } finally {
                    executor.shutdownNow();
                }
            }
        }
    }

    private static ArrayList<String> strings(int count) {
        ArrayList<String> strings = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            strings.add("s" + i);
        }
        return strings;
    }

    /**
     * Tests closes when peer sends disallowed class behavior.
     * @throws Exception if the test closes when peer sends disallowed class operation fails.
     */
    @Test
    public void testClosesWhenPeerSendsDisallowedClass() throws Exception {
        try (ServerSocket listener = new ServerSocket(0, 0, InetAddress.getLoopbackAddress())) {
            ExecutorService executor = Executors.newSingleThreadExecutor();
            Future<Connection> serverConnectionFuture = executor.submit(() -> {
                Socket socket = listener.accept();
                return Connection.make(socket, NetworkLimits.MESSAGE_FILTER);
            });
            Connection client = Connection.make(new InetSocketAddress(
                    InetAddress.getLoopbackAddress(), listener.getLocalPort()), NetworkLimits.MESSAGE_FILTER);
            Connection serverConnection = serverConnectionFuture.get(2, TimeUnit.SECONDS);

            try {
                client.sendObject(new Date());
                awaitConnectionClose(serverConnection);
                assertNotNull(serverConnection.getReaderFailure());
                assertReceiveFailsAfterRemoteClosure(client);
            } finally {
                client.close();
                serverConnection.close();
                executor.shutdownNow();
            }
        }
    }

    /**
     * Tests receive fails when peer closes behavior.
     * @throws Exception if the test receive fails when peer closes operation fails.
     */
    @Test
    public void testReceiveFailsWhenPeerCloses() throws Exception {
        EchoServer server = new EchoServer();
        server.startRunning(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0));
        Connection client = Connection.make(new InetSocketAddress(
                InetAddress.getLoopbackAddress(), server.getLocalPort()), NetworkLimits.MESSAGE_FILTER);

        client.close();
        try {
            assertReceiveFailsAfterRemoteClosure(client);
        } finally {
            server.stopRunning();
        }
    }

    /**
     * Tests default world passes deserialization filter behavior.
     * @throws Exception if the test default world passes deserialization filter operation fails.
     */
    @Test
    public void testDefaultWorldPassesDeserializationFilter() throws Exception {
        try (ServerSocket listener = new ServerSocket(0, 0, InetAddress.getLoopbackAddress())) {
            ExecutorService executor = Executors.newSingleThreadExecutor();
            Future<Connection> serverConnectionFuture = executor.submit(() ->
                    Connection.make(listener.accept(), NetworkLimits.MESSAGE_FILTER));
            Connection client = Connection.make(new InetSocketAddress(
                    InetAddress.getLoopbackAddress(), listener.getLocalPort()), NetworkLimits.MESSAGE_FILTER);
            Connection serverConnection = serverConnectionFuture.get(2, TimeUnit.SECONDS);
            World world = WorldGenerator.defaultWorld();

            try {
                client.sendObject(world);
                Serializable received;
                try {
                    received = serverConnection.receiveObject();
                } catch (IllegalStateException e) {
                    fail("World was rejected by the input filter: " + e.getCause());
                    return;
                }
                assertEquals(world, received);
            } finally {
                client.close();
                serverConnection.close();
                executor.shutdownNow();
            }
        }
    }

    /**
     * Tests composite track moves pass deserialization filtering.
     * @throws Exception if the composite track move cannot be sent.
     */
    @Test
    public void testCompositeTrackMovePassesDeserializationFilter() throws Exception {
        try (ServerSocket listener = new ServerSocket(0, 0, InetAddress.getLoopbackAddress())) {
            ExecutorService executor = Executors.newSingleThreadExecutor();
            Future<Connection> serverConnectionFuture = executor.submit(() ->
                    Connection.make(listener.accept(), NetworkLimits.MESSAGE_FILTER));
            Connection client = Connection.make(new InetSocketAddress(
                    InetAddress.getLoopbackAddress(), listener.getLocalPort()), NetworkLimits.MESSAGE_FILTER);
            Connection serverConnection = serverConnectionFuture.get(2, TimeUnit.SECONDS);
            Player player = new Player(3, "Test player");
            TrackPiece trackPiece = new TrackPiece(
                    TrackConfiguration.getFlatInstance("00000001"),
                    WorldGenerator.testTrackTypes().first(),
                    player.getId());
            CompositeMove move = new CompositeMove(List.of(
                    new ChangeTrackPieceMove(player, null, trackPiece, new IntPoint2D(2, 3)),
                    new ChangeTrackPieceMove(player, null, trackPiece, new IntPoint2D(3, 3)),
                    new RequireTrackConnectionMove(player, new IntPoint2D(2, 3), new IntPoint2D(3, 3))));

            try {
                client.sendObject(move);
                assertEquals(move, serverConnection.receiveObject());
                assertTrue(serverConnection.isOpen());
                assertNull(serverConnection.getReaderFailure());
            } finally {
                client.close();
                serverConnection.close();
                executor.shutdownNow();
            }
        }
    }

    /**
     * Performs await connection close.
     * @param connection the connection to use in the test.
     * @throws InterruptedException if the await connection close operation fails.
     */
    private static void awaitConnectionClose(Connection connection) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 2_000;
        while (connection.isOpen() && System.currentTimeMillis() < deadline) {
            Thread.sleep(10);
        }
        assertFalse(connection.isOpen(), "Connection should close after rejected input.");
    }

    /**
     * Asserts receive fails after remote closure.
     * @param connection the connection to use in the test.
     */
    private static void assertReceiveFailsAfterRemoteClosure(Connection connection) {
        TestUtils.assertThrows(IllegalStateException.class, connection::receiveObject);
    }
}
