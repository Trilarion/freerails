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
import freerails.client.service.host.GameCatalog;
import freerails.client.service.host.HostServices;
import freerails.client.settings.ClientSettings;
import freerails.client.viewmodel.launcher.LauncherViewModel.MessageKind;
import freerails.client.viewmodel.launcher.LauncherViewModel.PlayerNameMode;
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
    private String[] scenarios = {"south_america", "england"};
    private String[] savedGames = {"saved"};

    /**
     * Creates a launcher.
     *
     * @param forcedMode the launch mode of the role, or {@code null}
     * @return the launcher
     */
    private LauncherViewModel launcher(LaunchMode forcedMode) {
        GameCatalog catalog = new GameCatalog() {
            @Override
            public String[] getScenarioNames() {
                return scenarios;
            }

            @Override
            public String[] getSaveGameNames() {
                return savedGames;
            }
        };
        return new LauncherViewModel(host, catalog, forcedMode, true, ClientSettings.defaults(), savedSettings::add,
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

    /** Tests the first page and the selection of the first scenario. */
    public void testStartsOnTheGameTypePage() {
        LauncherViewModel launcher = launcher(null);

        assertEquals(Step.GAME_TYPE, launcher.currentStepProperty().get());
        assertEquals("south_america", launcher.selectedScenarioProperty().get());
        assertNull(launcher.selectedSavedGameProperty().get());
        assertTrue(launcher.nextEnabledProperty().get());
        assertFalse(launcher.backVisibleProperty().get());
    }

    /** Tests that hosting goes to the map page and joining to the client options. */
    public void testNextFollowsTheMode() {
        LauncherViewModel host = launcher(null);
        host.next();
        assertEquals(Step.MAP_SELECTION, host.currentStepProperty().get());
        host.back();
        assertEquals(Step.GAME_TYPE, host.currentStepProperty().get());

        LauncherViewModel join = launcher(null);
        join.modeProperty().set(LaunchMode.JOIN_GAME);
        join.next();
        assertEquals(Step.CLIENT_OPTIONS, join.currentStepProperty().get());
        assertTrue(join.remoteServerVisibleProperty().get());
    }

    /** Tests that a scenario and a saved game are never selected together. */
    public void testScenarioAndSavedGameExcludeEachOther() {
        LauncherViewModel launcher = launcher(null);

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

    /** Tests the server-only role from the map page to closing the launcher. */
    public void testServerOnly() {
        LauncherViewModel launcher = launcher(LaunchMode.SERVER_ONLY);
        assertFalse(launcher.isModeSelectable(LaunchMode.HOST_GAME));
        launcher.next();
        launcher.serverPortProperty().set("1234");

        launcher.next();

        assertEquals(List.of("listen 1234"), host.calls);
        assertEquals(Step.CONNECTED_PLAYERS, launcher.currentStepProperty().get());
        assertEquals("Listening on port 1234.", launcher.statusProperty().get());
        assertEquals("Start server", launcher.nextTextProperty().get());
        assertEquals(List.of("No players are connected."), launcher.connectedPlayers());

        launcher.next();
        assertEquals(List.of("listen 1234", "start south_america"), host.calls);
        assertEquals("Close", launcher.nextTextProperty().get());
        assertFalse(launcher.finishedProperty().get());

        launcher.next();
        assertTrue(launcher.finishedProperty().get());
    }

    /** Tests that the players of a saved game are offered as names. */
    public void testSavedGameOffersItsPlayers() {
        host.playerNames = List.of("Alice", "Bob");
        LauncherViewModel launcher = launcher(null);
        launcher.selectedSavedGameProperty().set("saved");
        launcher.next();

        launcher.next();

        assertEquals(List.of("load saved"), host.calls);
        assertEquals(Step.CLIENT_OPTIONS, launcher.currentStepProperty().get());
        assertEquals(PlayerNameMode.CHOICE, launcher.playerNameModeProperty().get());
        assertEquals(List.of("Alice", "Bob"), launcher.playerNameChoices());
        assertEquals("Alice", launcher.selectedPlayerName());
    }

    /** Tests that the only player of a saved game is fixed. */
    public void testSavedGameWithOnePlayerFixesTheName() {
        host.playerNames = List.of("Alice");
        LauncherViewModel launcher = launcher(null);
        launcher.selectedSavedGameProperty().set("saved");
        launcher.next();
        launcher.next();

        assertEquals(PlayerNameMode.FIXED, launcher.playerNameModeProperty().get());
        assertEquals("Alice", launcher.selectedPlayerName());
    }

    /** Tests that a failed operation is shown as a warning and ends the busy state. */
    public void testFailedOperationShowsWarning() {
        host.failure = new IOException("The saved game is broken.");
        LauncherViewModel launcher = launcher(null);
        launcher.selectedSavedGameProperty().set("saved");
        launcher.next();

        launcher.next();

        assertEquals(Step.MAP_SELECTION, launcher.currentStepProperty().get());
        assertEquals("The saved game is broken.", launcher.statusProperty().get());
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
    private static final class FakeHost implements HostServices {

        private final List<String> calls = new ArrayList<>();
        private List<String> playerNames = List.of();
        private Exception failure;
        private Consumer<List<String>> listener;

        @Override
        public CompletableFuture<Integer> startHosting(int port) {
            calls.add("listen " + port);
            return result(port);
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
        public CompletableFuture<List<String>> playerNames() {
            return result(playerNames);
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
