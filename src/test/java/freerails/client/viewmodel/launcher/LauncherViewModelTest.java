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
import freerails.client.settings.ClientSettings;
import freerails.client.settings.ServerTokens;
import freerails.client.viewmodel.launcher.LauncherViewModel.MessageKind;
import freerails.client.viewmodel.launcher.LauncherViewModel.Step;
import freerails.util.TestUtils;
import freerails.client.service.host.LocalServer;
import junit.framework.TestCase;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Tests the launcher's pages, validation, and operations with fake local server operations.
 */
public class LauncherViewModelTest extends TestCase {

    private static final UiExecutor UI = Runnable::run;

    private final FakeHost host = new FakeHost();
    private final List<ClientSettings> savedSettings = new ArrayList<>();

    /**
     * Creates a launcher.
     *
     * @param forcedMode the launch mode of the role, or {@code null}
     * @return the launcher
     */
    private LauncherViewModel launcher(LaunchMode forcedMode) {
        return new LauncherViewModel(host, ServerTokens.inMemory(), forcedMode, true, ClientSettings.defaults(), savedSettings::add,
                name -> {
                    throw new AssertionError("No client is connected in these tests.");
                }, UI);
    }

    /** Checks that both ends of the port range are accepted. */
    public void testParsePortAcceptsRangeBoundaries() {
        assertEquals(0, LaunchForm.parsePort("0"));
        assertEquals(65535, LaunchForm.parsePort("65535"));
    }

    /** Checks that malformed and out-of-range ports are rejected with a useful message. */
    public void testParsePortRejectsInvalidValues() {
        for (String value : new String[]{null, "", "not a port", "-1", "65536"}) {
            IllegalArgumentException exception = TestUtils.assertThrows(IllegalArgumentException.class,
                    () -> LaunchForm.parsePort(value));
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
     * server, and that the server-only role is a hosting client too.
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
        assertEquals(Step.CLIENT_OPTIONS, serverOnly.currentStepProperty().get());
        assertTrue(serverOnly.serverPortVisibleProperty().get());
        assertFalse(serverOnly.remoteServerVisibleProperty().get());
        assertEquals(List.of(), host.calls);
    }

    /** Tests that a client-only role may only join. */
    public void testClientOnlyRoleJoins() {
        LauncherViewModel launcher = new LauncherViewModel(null, ServerTokens.inMemory(), null, false, ClientSettings.defaults(),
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

        launcher.choice().selectedSavedGameProperty().set("saved");
        assertNull(launcher.choice().selectedScenarioProperty().get());

        launcher.choice().selectedScenarioProperty().set("england");
        assertNull(launcher.choice().selectedSavedGameProperty().get());
    }

    /** Tests that an invalid port disables the next button and says why. */
    public void testInvalidPortDisablesNext() {
        LauncherViewModel launcher = launcher(null);
        launcher.next();

        launcher.form().serverPortProperty().set("70000");

        assertFalse(launcher.nextEnabledProperty().get());
        assertEquals(LaunchForm.INVALID_PORT, launcher.statusProperty().get());
        assertEquals(MessageKind.ERROR, launcher.statusKindProperty().get());

        launcher.form().serverPortProperty().set("1234");
        assertTrue(launcher.nextEnabledProperty().get());
        assertEquals("", launcher.statusProperty().get());
        assertEquals(1234, savedSettings.getLast().serverPort());
    }

    /** Tests that an empty player name disables the next button. */
    public void testEmptyNameDisablesNext() {
        LauncherViewModel launcher = launcher(null);
        launcher.next();

        launcher.form().playerNameProperty().set("");

        assertFalse(launcher.nextEnabledProperty().get());
        assertEquals("Please set a name for your player.", launcher.statusProperty().get());
    }

    /** Tests that the server-only role starts its local server like hosting does, open to the network. */
    public void testServerOnlyNamesTheHost() {
        LauncherViewModel launcher = launcher(LaunchMode.SERVER_ONLY);
        assertFalse(launcher.isModeSelectable(LaunchMode.HOST_GAME));
        launcher.next();
        launcher.form().playerNameProperty().set("Alice");
        launcher.form().serverPortProperty().set("1234");
        host.failure = new IOException("The port is in use.");

        launcher.next();

        assertEquals(List.of("start 1234 open"), host.calls);
        assertEquals("The port is in use.", launcher.statusProperty().get());
        assertFalse(launcher.finishedProperty().get());
    }

    /** Tests that hosting lets the local server listen with the player as host. */
    public void testHostingNamesTheHost() {
        LauncherViewModel launcher = launcher(null);
        launcher.next();
        launcher.form().playerNameProperty().set("Alice");
        launcher.form().serverPortProperty().set("1234");
        host.failure = new IOException("The port is in use.");

        launcher.next();

        assertEquals(List.of("start 1234"), host.calls);
        assertEquals(Step.CLIENT_OPTIONS, launcher.currentStepProperty().get());
        assertEquals("The port is in use.", launcher.statusProperty().get());
        assertEquals(MessageKind.WARNING, launcher.statusKindProperty().get());
        assertFalse(launcher.busyProperty().get());
        assertTrue(launcher.nextEnabledProperty().get());
    }

    /** Records the starts asked of the local server. */
    private final class FakeHost implements LocalServer {

        private final List<String> calls = new ArrayList<>();
        private Exception failure;

        @Override
        public CompletableFuture<Started> start(int port, boolean openToNetwork) {
            calls.add("start " + port + (openToNetwork ? " open" : ""));
            return result(new Started(port, "token"));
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
