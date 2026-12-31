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

package freerails.client.viewmodel.game;

import freerails.client.audio.SoundService;
import freerails.client.runtime.GameClient;
import freerails.client.session.ClientSession;
import freerails.client.viewmodel.map.GameOptions;
import freerails.io.scenario.ClasspathScenarioSource;
import freerails.model.MapFixtureFactory2;
import freerails.model.world.World;
import freerails.network.AbstractFreerailsServerTestCase;
import freerails.network.message.NoSeatCommandToClient;
import freerails.network.message.ResyncWorldCommandToClient;
import freerails.network.message.SetWorldCommandToClient;
import freerails.network.message.ShowMessageCommandToClient;
import freerails.server.GameServerInspector;
import freerails.util.TestUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Tests the life of a game: the view models of a new world, of a resynchronized one, and of a
 * lost seat, and the shutdown.
 */
public class GameLifecycleTest extends AbstractFreerailsServerTestCase {

    private final Queue<Runnable> uiTasks = new ConcurrentLinkedQueue<>();
    private ClientSession session;
    private GameViewModel game;

    @BeforeEach
    @Override
    protected void setUp() throws Exception {
        super.setUp();
        World world = MapFixtureFactory2.getCopy();
        session = new ClientSession(world.getPlayer(0).getName());
        game = new GameViewModel(new GameClient(session, SoundService.SILENT), new GameOptions(), uiTasks::add);
    }

    @AfterEach
    @Override
    protected void tearDown() throws Exception {
        game.stop();
        super.tearDown();
    }

    /** Tests that a new game of a local server gives the view models and the title. */
    @Test
    public void testNewGameOfALocalServer() throws Exception {
        CompletableFuture<?> connected = game.connect(getIpAddress(), getPort(), null);
        game.start();
        pumpUntil(connected::isDone);

        GameServerInspector.join(server, 0);
        server.newGame(new ClasspathScenarioSource().names().getFirst());
        pumpUntil(() -> game.viewModelsProperty().get() != null);

        String railroad = session.getWorld().getRailroadName(session.getPlayer());
        pumpUntil(() -> (railroad + " - Freerails").equals(game.titleProperty().get()));
    }

    /** Tests that a resynchronization keeps the view models and a new world replaces them. */
    @Test
    public void testResynchronizationKeepsTheViewModels() {
        receive(new SetWorldCommandToClient(MapFixtureFactory2.getCopy(), 0));
        GameViewModelSet first = game.viewModelsProperty().get();
        assertNotNull(first);

        receive(new ResyncWorldCommandToClient(MapFixtureFactory2.getCopy(), 0));
        assertSame(first, game.viewModelsProperty().get());

        receive(new SetWorldCommandToClient(MapFixtureFactory2.getCopy(), 0));
        assertNotSame(first, game.viewModelsProperty().get());
    }

    /** Tests that a lost seat closes the view models and shows why. */
    @Test
    public void testLostSeatClosesTheGame() {
        receive(new SetWorldCommandToClient(MapFixtureFactory2.getCopy(), 0));

        receive(new NoSeatCommandToClient("No seat"));

        assertNull(game.viewModelsProperty().get());
        assertEquals("No seat", game.statusMessageProperty().get().text());
    }

    /** Tests that the view sees a message again that is shown twice, so it stays its full time. */
    @Test
    public void testRepeatedMessageIsAChange() {
        List<String> shown = new ArrayList<>();
        game.statusMessageProperty().addListener((observable, oldValue, newValue) -> shown.add(newValue.text()));

        receive(new ShowMessageCommandToClient("Saved"));
        receive(new ShowMessageCommandToClient("Saved"));

        assertEquals(List.of("Saved", "Saved"), shown);
    }

    /** Tests that stopping disconnects from the server and ends the game thread, once. */
    @Test
    public void testStopDisconnects() throws Exception {
        CompletableFuture<?> connected = game.connect(getIpAddress(), getPort(), null);
        game.start();
        pumpUntil(connected::isDone);

        game.stop();
        game.stop();

        pumpUntil(() -> GameServerInspector.openConnections(server) == 0);
        TestUtils.assertThrows(RejectedExecutionException.class,
                () -> game.connect(getIpAddress(), getPort(), null));
    }

    /** Tests that updates that still wait when the game stops do not ask the ended game thread. */
    @Test
    public void testIgnoresWaitingUpdatesAfterStop() {
        receive(new SetWorldCommandToClient(MapFixtureFactory2.getCopy(), 0));
        GameViewModelSet shown = game.viewModelsProperty().get();
        // The resynchronized world refreshes the names and the figures, and the new world shows a game.
        session.processMessage(new ResyncWorldCommandToClient(MapFixtureFactory2.getCopy(), 0));
        session.processMessage(new SetWorldCommandToClient(MapFixtureFactory2.getCopy(), 0));
        assertFalse(uiTasks.isEmpty());

        game.stop();
        runUiTasks();

        assertSame(shown, game.viewModelsProperty().get());
    }

    /**
     * Passes a message to the session, as the server would, and runs the resulting tasks of the
     * user interface.
     *
     * @param message the message
     */
    private void receive(freerails.network.message.MessageToClient message) {
        session.processMessage(message);
        runUiTasks();
    }

    /** Runs the waiting tasks of the user interface on this thread. */
    private void runUiTasks() {
        for (Runnable task = uiTasks.poll(); task != null; task = uiTasks.poll()) {
            task.run();
        }
    }

    /**
     * Lets the server and the user interface work until a condition holds.
     *
     * @param condition the condition
     * @throws InterruptedException if the thread is interrupted
     */
    private void pumpUntil(BooleanSupplier condition) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 10_000;
        while (!condition.getAsBoolean()) {
            if (System.currentTimeMillis() > deadline) {
                fail("Timed out: " + game.statusMessageProperty().get().text());
            }
            server.update();
            runUiTasks();
            Thread.sleep(10);
        }
    }
}
