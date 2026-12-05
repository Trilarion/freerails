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

package freerails.client.session;

import freerails.client.ClientProperties;
import freerails.client.ModelRootProperty;
import freerails.model.MapFixtureFactory2;
import freerails.model.player.Player;
import freerails.model.construction.BuildTrackStrategy;
import freerails.model.world.UnmodifiableWorld;
import freerails.model.world.World;
import freerails.move.game.AddPlayerMove;
import freerails.network.message.CommandToServer;
import freerails.network.message.RefreshGameListsCommandToServer;
import freerails.network.message.ServerCommandReceiver;
import junit.framework.TestCase;

import java.util.ArrayList;
import java.util.List;

/**
 * Tests that a game session is complete from construction on.
 */
public class GameSessionImplTest extends TestCase {

    private World world;
    private Player player;

    /**
     * Creates a world with one player.
     */
    @Override
    protected void setUp() {
        world = MapFixtureFactory2.getCopy();
        player = world.getPlayer(0);
    }

    /**
     * Tests that the constructor exposes its parts and sets the default build track strategy.
     */
    public void testConstructionSetsWorldDependentState() {
        ClientProperties properties = new ClientProperties();
        GameSessionImpl gameSession = new GameSessionImpl(
                properties, world, player, new TestMoveReceiver(world), message -> {
                }, new MoveDispatcher());

        assertEquals(world.getMapSize(), gameSession.getWorld().getMapSize());
        assertSame(player, gameSession.getPlayer());
        assertSame(properties, gameSession.getProperties());
        assertTrue(properties.getProperty(ModelRootProperty.BUILD_TRACK_STRATEGY) instanceof BuildTrackStrategy);
    }

    /**
     * Tests that replacing the world keeps the world object and the client properties, and reads
     * from the new world.
     */
    public void testReplaceWorldKeepsWorldObjectAndProperties() {
        ClientProperties properties = new ClientProperties();
        GameSessionImpl gameSession = new GameSessionImpl(
                properties, world, player, new TestMoveReceiver(world), message -> {
                }, new MoveDispatcher());
        UnmodifiableWorld view = gameSession.getWorld();
        Object strategy = properties.getProperty(ModelRootProperty.BUILD_TRACK_STRATEGY);
        World replacement = MapFixtureFactory2.getCopy();
        int players = replacement.getPlayers().size();
        new AddPlayerMove(new Player(players, "other")).apply(replacement);

        gameSession.replaceWorld(replacement);

        assertSame(view, gameSession.getWorld());
        assertEquals(players + 1, gameSession.getWorld().getPlayers().size());
        assertSame(strategy, properties.getProperty(ModelRootProperty.BUILD_TRACK_STRATEGY));
    }

    /**
     * Tests that commands go to the server command receiver.
     */
    public void testSendsCommandsToReceiver() {
        List<CommandToServer> sent = new ArrayList<>();
        ServerCommandReceiver receiver = sent::add;
        GameSessionImpl gameSession = new GameSessionImpl(
                new ClientProperties(), world, player, new TestMoveReceiver(world), receiver, new MoveDispatcher());
        CommandToServer command = new RefreshGameListsCommandToServer();

        gameSession.sendCommand(command);

        assertEquals(List.of(command), sent);
    }

    /**
     * Tests that the constructor rejects every missing part.
     */
    public void testRejectsMissingParts() {
        ClientProperties properties = new ClientProperties();
        TestMoveReceiver moveReceiver = new TestMoveReceiver(world);
        ServerCommandReceiver commandReceiver = message -> {
        };
        MoveDispatcher fork = new MoveDispatcher();

        assertRejected(() -> new GameSessionImpl(null, world, player, moveReceiver, commandReceiver, fork));
        assertRejected(() -> new GameSessionImpl(properties, null, player, moveReceiver, commandReceiver, fork));
        assertRejected(() -> new GameSessionImpl(properties, world, null, moveReceiver, commandReceiver, fork));
        assertRejected(() -> new GameSessionImpl(properties, world, player, null, commandReceiver, fork));
        assertRejected(() -> new GameSessionImpl(properties, world, player, moveReceiver, null, fork));
        assertRejected(() -> new GameSessionImpl(properties, world, player, moveReceiver, commandReceiver, null));
    }

    /**
     * Asserts that creating a game session throws a {@link NullPointerException}.
     *
     * @param construction creates the game session
     */
    private static void assertRejected(Runnable construction) {
        try {
            construction.run();
            fail("Expected a NullPointerException");
        } catch (NullPointerException expected) {
            // expected
        }
    }
}
