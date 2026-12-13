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

package freerails.client.viewmodel.launcher;

import freerails.client.audio.SoundService;
import freerails.client.runtime.GameClient;
import freerails.client.service.host.LocalServer;
import freerails.client.settings.ClientSettings;
import freerails.client.settings.ServerTokens;
import freerails.client.viewmodel.game.GameViewModel;
import freerails.io.scenario.ClasspathScenarioSource;
import freerails.server.GameServerInspector;
import freerails.network.AbstractFreerailsServerTestCase;
import freerails.network.message.SetServerStatsCommandToClient.Stats;

import java.util.List;
import java.util.Queue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.BooleanSupplier;

/**
 * Tests the launcher from joining a local server through its lobby to the start of the game.
 */
public class LauncherLobbyTest extends AbstractFreerailsServerTestCase {

    private final Queue<Runnable> uiTasks = new ConcurrentLinkedQueue<>();

    /**
     * Tests that the lobby shows who is logged on and the server's games, and that the launcher
     * finishes when the game starts.
     *
     * @throws InterruptedException if the thread is interrupted
     */
    public void testJoinsTheLobbyAndFinishesWhenTheGameStarts() throws InterruptedException {
        LauncherViewModel launcher = new LauncherViewModel(null, ServerTokens.inMemory(), null, false, ClientSettings.defaults(),
                settings -> {},
                name -> new GameViewModel(new GameClient(name, SoundService.SILENT), false, sounds -> {},
                        uiTasks::add),
                uiTasks::add);
        launcher.next();
        launcher.form().playerNameProperty().set("Alice");
        launcher.form().remoteHostProperty().set(getIpAddress());
        launcher.form().remotePortProperty().set(String.valueOf(getPort()));
        try {
            launcher.next();

            pumpUntil(() -> launcher.currentStepProperty().get() == LauncherViewModel.Step.LOBBY);
            pumpUntil(() -> launcher.lobby().users().equals(List.of("Alice")));
            pumpUntil(() -> !launcher.choice().scenarios().isEmpty());
            assertFalse(launcher.lobby().hostProperty().get());
            assertFalse(launcher.nextEnabledProperty().get());

            GameServerInspector.join(server, 0);
            server.newGame(new ClasspathScenarioSource().names().getFirst());
            pumpUntil(() -> launcher.finishedProperty().get());
        } finally {
            launcher.stop();
        }
    }

    /**
     * Tests that the memory of a server the launcher started says that it includes the client's.
     *
     * @throws InterruptedException if the thread is interrupted
     */
    public void testMemoryOfAStartedServerIncludesTheClient() throws InterruptedException {
        LauncherViewModel launcher = new LauncherViewModel(
                (port, openToNetwork) -> CompletableFuture.completedFuture(new LocalServer.Started(getPort(), "")),
                ServerTokens.inMemory(), LaunchMode.HOST_GAME, false, ClientSettings.defaults(), settings -> {},
                name -> new GameViewModel(new GameClient(name, SoundService.SILENT), false, sounds -> {},
                        uiTasks::add),
                uiTasks::add);
        launcher.form().playerNameProperty().set("Alice");
        try {
            while (launcher.currentStepProperty().get() != LauncherViewModel.Step.CLIENT_OPTIONS) {
                launcher.next();
            }
            launcher.next();
            pumpUntil(() -> launcher.currentStepProperty().get() == LauncherViewModel.Step.LOBBY);

            launcher.lobby().serverStatsChanged(new Stats(0, 1, 1, false, 0, 0, 0, 0, 1, -1, 0, 0));
            assertEquals("0 of 0 MB (including this client)",
                    launcher.lobby().statisticsProperty().get().getLast().value());
        } finally {
            launcher.stop();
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
                fail("Timed out.");
            }
            server.update();
            for (Runnable task = uiTasks.poll(); task != null; task = uiTasks.poll()) {
                task.run();
            }
            Thread.sleep(10);
        }
    }
}
