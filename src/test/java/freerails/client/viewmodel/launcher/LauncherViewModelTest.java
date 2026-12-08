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

import freerails.client.concurrent.UiExecutor;
import freerails.client.service.host.HostServices;
import freerails.client.service.host.HostServices.GameLists;
import freerails.client.settings.ClientSettings;
import freerails.client.viewmodel.launcher.LauncherViewModel.MessageKind;
import freerails.client.viewmodel.launcher.LauncherViewModel.Step;
import freerails.util.TestUtils;
import junit.framework.TestCase;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/**
 * Tests the launcher's pages, validation, and operations with fake local server operations.
 */
public class LauncherViewModelTest extends TestCase {

    private static final UiExecutor UI = Runnable::run;

    private final FakeHost host = new FakeHost();
    private final List<ClientSettings> savedSettings = new ArrayList<>();
    private final List<String> scenarios = List.of("south_america", "england");
    private final List<String> savedGames = List.of("saved");

    /**
     * Creates a launcher.
     *
     * @param forcedMode the launch mode of the role, or {@code null}
     * @return the launcher
     */
    private LauncherViewModel launcher(LaunchMode forcedMode) {
        return new LauncherViewModel(host, forcedMode, true, ClientSettings.defaults(), savedSettings::add,
                name -> {
                    throw new AssertionError("No client is connected in these tests.");
                }, UI);
    }

    /** Checks that both ends of the port range are accepted. */
    public void testParsePortAcceptsRangeBoundaries() {
        assertEquals(0, LauncherViewModel.parsePort("0"));
        assertEquals(65535, LauncherViewModel.parsePort("65535"));
    }

    /** Checks that malformed and out-of-range ports are rejected with a useful message. */
    public void testParsePortRejectsInvalidValues() {
        for (String value : new String[]{null, "", "not a port", "-1", "65536"}) {
            IllegalArgumentException exception = TestUtils.assertThrows(IllegalArgumentException.class,
                    () -> LauncherViewModel.parsePort(value));
            assertEquals("A valid port value is between 0 and 65535.", exception.getMessage());
        }
    }

    /** Tests the first page. */
    public void testStartsOnTheGameTypePage() {
        LauncherViewModel launcher = launcher(null);

        assertEquals(Step.GAME_TYPE, launcher.currentStepProperty().get());
        assertTrue(launcher.nextEnabledProperty().get());
        assertFalse(launcher.backVisibleProperty().get());
        assertNull(launcher.lobby());
    }

    /**
     * Tests that hosting and joining go to the player page, with the local port or the remote
     * server, and that the server-only role reads the local server's games.
     */
    public void testNextFollowsTheMode() {
        LauncherViewModel hosting = launcher(null);
        hosting.next();
        assertEquals(Step.CLIENT_OPTIONS, hosting.currentStepProperty().get());
        assertTrue(hosting.serverPortVisibleProperty().get());
        assertFalse(hosting.remoteServerVisibleProperty().get());
        assertEquals("Log on", hosting.nextTextProperty().get());
        hosting.back();
        assertEquals(Step.GAME_TYPE, hosting.currentStepProperty().get());

        LauncherViewModel join = launcher(null);
        join.modeProperty().set(LaunchMode.JOIN_GAME);
        join.next();
        assertEquals(Step.CLIENT_OPTIONS, join.currentStepProperty().get());
        assertTrue(join.remoteServerVisibleProperty().get());
        assertFalse(join.serverPortVisibleProperty().get());

        LauncherViewModel serverOnly = launcher(LaunchMode.SERVER_ONLY);
        serverOnly.next();
        assertEquals(Step.MAP_SELECTION, serverOnly.currentStepProperty().get());
        assertEquals(List.of("lists"), host.calls);
        assertEquals(scenarios, serverOnly.scenarios());
        assertEquals(savedGames, serverOnly.savedGames());
        assertEquals("south_america", serverOnly.selectedScenarioProperty().get());
        assertTrue(serverOnly.mapChoiceEnabledProperty().get());
    }

    /** Tests that a client-only role may only join. */
    public void testClientOnlyRoleJoins() {
        LauncherViewModel launcher = new LauncherViewModel(null, null, false, ClientSettings.defaults(),
                savedSettings::add, name -> {
                    throw new AssertionError("No client is connected in these tests.");
                }, UI);

        assertEquals(LaunchMode.JOIN_GAME, launcher.modeProperty().get());
        assertFalse(launcher.isModeSelectable(LaunchMode.HOST_GAME));
        assertTrue(launcher.isModeSelectable(LaunchMode.JOIN_GAME));
    }

    /** Tests that a scenario and a saved game are never selected together. */
    public void testScenarioAndSavedGameExcludeEachOther() {
        LauncherViewModel launcher = launcher(LaunchMode.SERVER_ONLY);
        launcher.next();

        launcher.selectedSavedGameProperty().set("saved");
        assertNull(launcher.selectedScenarioProperty().get());

        launcher.selectedScenarioProperty().set("england");
        assertNull(launcher.selectedSavedGameProperty().get());
    }

    /** Tests that an invalid port disables the next button and says why. */
    public void testInvalidPortDisablesNext() {
        LauncherViewModel launcher = launcher(null);
        launcher.next();

        launcher.serverPortProperty().set("70000");

        assertFalse(launcher.nextEnabledProperty().get());
        assertEquals(LauncherViewModel.INVALID_PORT, launcher.statusProperty().get());
        assertEquals(MessageKind.ERROR, launcher.statusKindProperty().get());

        launcher.serverPortProperty().set("1234");
        assertTrue(launcher.nextEnabledProperty().get());
        assertEquals("", launcher.statusProperty().get());
        assertEquals(1234, savedSettings.getLast().serverPort());
    }

    /** Tests that an empty player name disables the next button. */
    public void testEmptyNameDisablesNext() {
        LauncherViewModel launcher = launcher(null);
        launcher.next();

        launcher.playerNameProperty().set("");

        assertFalse(launcher.nextEnabledProperty().get());
        assertEquals("Please set a name for your player.", launcher.statusProperty().get());
    }

    /** Tests the server-only role from the map page to closing the launcher. */
    public void testServerOnly() {
        LauncherViewModel launcher = launcher(LaunchMode.SERVER_ONLY);
        assertFalse(launcher.isModeSelectable(LaunchMode.HOST_GAME));
        launcher.next();
        launcher.serverPortProperty().set("1234");

        launcher.next();

        assertEquals(List.of("lists", "listen 1234 as null"), host.calls);
        assertEquals(Step.CONNECTED_PLAYERS, launcher.currentStepProperty().get());
        assertEquals("Listening on port 1234.", launcher.statusProperty().get());
        assertEquals("Start server", launcher.nextTextProperty().get());
        assertEquals(List.of("No players are connected."), launcher.connectedPlayers());

        launcher.next();
        assertEquals(List.of("lists", "listen 1234 as null", "start south_america"), host.calls);
        assertEquals("Close", launcher.nextTextProperty().get());
        assertFalse(launcher.finishedProperty().get());

        launcher.next();
        assertTrue(launcher.finishedProperty().get());
    }

    /** Tests that the server-only role loads a selected saved game. */
    public void testServerOnlyLoadsASavedGame() {
        LauncherViewModel launcher = launcher(LaunchMode.SERVER_ONLY);
        launcher.next();
        launcher.selectedSavedGameProperty().set("saved");
        launcher.next();

        launcher.next();

        assertEquals("load saved", host.calls.getLast());
    }

    /** Tests that hosting lets the local server listen with the player as host. */
    public void testHostingNamesTheHost() {
        LauncherViewModel launcher = launcher(null);
        launcher.next();
        launcher.playerNameProperty().set("Alice");
        launcher.serverPortProperty().set("1234");
        host.failure = new IOException("The port is in use.");

        launcher.next();

        assertEquals(List.of("listen 1234 as Alice"), host.calls);
        assertEquals(Step.CLIENT_OPTIONS, launcher.currentStepProperty().get());
        assertEquals("The port is in use.", launcher.statusProperty().get());
        assertEquals(MessageKind.WARNING, launcher.statusKindProperty().get());
        assertFalse(launcher.busyProperty().get());
        assertTrue(launcher.nextEnabledProperty().get());
    }

    /** Tests that the connected players are shown as the server reports them. */
    public void testShowsConnectedPlayers() {
        LauncherViewModel launcher = launcher(null);

        host.listener.accept(List.of("Alice"));

        assertEquals(List.of("Alice"), launcher.connectedPlayers());
    }

    /** Records the operations asked of the local server. */
    private final class FakeHost implements HostServices {

        private final List<String> calls = new ArrayList<>();
        private Exception failure;
        private Consumer<List<String>> listener;

        @Override
        public CompletableFuture<Integer> startHosting(int port, String hostName) {
            calls.add("listen " + port + " as " + hostName);
            return result(port);
        }

        @Override
        public CompletableFuture<GameLists> gameLists() {
            calls.add("lists");
            return result(new GameLists(scenarios, savedGames));
        }

        @Override
        public CompletableFuture<Void> loadGame(String saveGameName) {
            calls.add("load " + saveGameName);
            return result(null);
        }

        @Override
        public CompletableFuture<Void> startServerGame(String scenarioName) {
            calls.add("start " + scenarioName);
            return result(null);
        }

        @Override
        public void addConnectedPlayersListener(Consumer<List<String>> newListener) {
            listener = newListener;
            newListener.accept(List.of());
        }

        /**
         * Returns a result, or the failure if one is set.
         *
         * @param value the result
         * @param <T> the result type
         * @return the future
         */
        private <T> CompletableFuture<T> result(T value) {
            return failure == null ? CompletableFuture.completedFuture(value) : CompletableFuture.failedFuture(failure);
        }
    }
}
