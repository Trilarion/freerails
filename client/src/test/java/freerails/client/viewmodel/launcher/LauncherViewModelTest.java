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
import freerails.client.i18n.Messages;
import freerails.client.service.host.LocalServer;
import freerails.client.service.host.RunningServer;
import freerails.client.settings.ClientSettings;
import freerails.client.settings.Language;
import freerails.client.settings.ServerTokens;
import freerails.client.settings.SettingsStore;
import freerails.client.viewmodel.launcher.LauncherViewModel.MessageKind;
import freerails.client.viewmodel.launcher.LauncherViewModel.Step;
import freerails.util.TestUtils;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests the launcher's first page: the servers it offers, the validation, and starting a server.
 * Its lobby is tested in {@link LauncherLobbyTest}.
 */
public class LauncherViewModelTest {

    private static final UiExecutor UI = Runnable::run;

    private final FakeServer server = new FakeServer();
    private final List<ClientSettings> savedSettings = new ArrayList<>();

    /**
     * Creates the launcher of a user who may start a server.
     *
     * @param serverRole whether the application was started to run a server
     * @param settings the settings
     * @return the launcher
     */
    private LauncherViewModel launcher(boolean serverRole, ClientSettings settings) {
        return new LauncherViewModel(server, null, ServerTokens.inMemory(), serverRole, settings, savedSettings::add,
                name -> {
                    throw new AssertionError("No client is connected in these tests.");
                }, UI);
    }

    /**
     * Creates the launcher of a user whose other process has the server.
     *
     * @param running the server that runs, which may change
     * @return the launcher
     */
    private LauncherViewModel secondLauncher(AtomicReference<RunningServer> running) {
        return new LauncherViewModel(null, () -> Optional.ofNullable(running.get()), ServerTokens.inMemory(), false,
                ClientSettings.defaults(), savedSettings::add, name -> {
                    throw new AssertionError("No client is connected in these tests.");
                }, UI);
    }

    /** Checks that both ends of the port range are accepted. */
    @Test
    public void testParsePortAcceptsRangeBoundaries() {
        assertEquals(0, LaunchForm.parsePort("0"));
        assertEquals(65535, LaunchForm.parsePort("65535"));
    }

    /** Checks that malformed and out-of-range ports are rejected with a useful message. */
    @Test
    public void testParsePortRejectsInvalidValues() {
        for (String value : new String[]{null, "", "not a port", "-1", "65536"}) {
            IllegalArgumentException exception = TestUtils.assertThrows(IllegalArgumentException.class,
                    () -> LaunchForm.parsePort(value));
            assertEquals("A valid port value is between 0 and 65535.", exception.getMessage());
        }
    }

    /** Tests that the launcher starts ready to connect to a server on this computer. */
    @Test
    public void testStartsReadyToPlayOnThisComputer() {
        LauncherViewModel launcher = launcher(false, ClientSettings.defaults());

        assertEquals(Step.CONNECT, launcher.currentStepProperty().get());
        assertEquals(ServerChoice.THIS_COMPUTER, launcher.form().serverChoiceProperty().get());
        assertTrue(launcher.isOffered(ServerChoice.OTHER_SERVER));
        assertTrue(launcher.startsServer());
        assertFalse(launcher.form().openToNetworkProperty().get());
        assertTrue(launcher.connectEnabledProperty().get());
        assertNull(launcher.lobby());
        assertEquals("", launcher.disconnectWarning());
    }

    /** Tests that the user is told about a settings file that could not be used, and can still connect. */
    @Test
    public void testReportsAProblemWithTheSettings() {
        LauncherViewModel launcher = launcher(false, ClientSettings.defaults());

        launcher.reportSettingsProblem(
                new SettingsStore.Loaded(ClientSettings.defaults(), SettingsStore.Problem.NONE, null));
        assertNull(launcher.statusKindProperty().get());

        launcher.reportSettingsProblem(
                new SettingsStore.Loaded(ClientSettings.defaults(), SettingsStore.Problem.DAMAGED, "old.damaged"));
        assertEquals(MessageKind.WARNING, launcher.statusKindProperty().get());
        assertTrue(launcher.statusProperty().get().contains("old.damaged"));
        assertTrue(launcher.connectEnabledProperty().get());

        // The view looks for the server whenever its window gets the focus; that keeps the message.
        launcher.lookForServer();
        assertEquals(MessageKind.WARNING, launcher.statusKindProperty().get());

        launcher.reportSettingsProblem(
                new SettingsStore.Loaded(ClientSettings.defaults(), SettingsStore.Problem.UNUSABLE, null));
        assertEquals(Messages.text("launcher.settings.unusable"), launcher.statusProperty().get());
    }

    /** Tests that the choice of the server is remembered. */
    @Test
    public void testRemembersTheServerChoice() {
        LauncherViewModel launcher = launcher(false, ClientSettings.defaults());
        launcher.form().serverChoiceProperty().set(ServerChoice.OTHER_SERVER);
        assertTrue(savedSettings.getLast().joinsOtherServer());

        LauncherViewModel next = launcher(false, savedSettings.getLast());
        assertEquals(ServerChoice.OTHER_SERVER, next.form().serverChoiceProperty().get());
    }

    /** Tests that the language is remembered, and that the note about the restart follows the choice. */
    @Test
    public void testRemembersTheLanguage() {
        LauncherViewModel launcher = launcher(false, ClientSettings.defaults());
        assertEquals(Language.SYSTEM, launcher.form().languageProperty().get());
        assertFalse(launcher.form().languageChangedBinding().get());

        launcher.form().languageProperty().set(Language.GERMAN);
        assertEquals(Language.GERMAN, savedSettings.getLast().language());
        assertTrue(launcher.form().languageChangedBinding().get());

        // Other changes keep the language.
        launcher.form().playerNameProperty().set("Anna");
        assertEquals(Language.GERMAN, savedSettings.getLast().language());

        launcher.form().languageProperty().set(Language.SYSTEM);
        assertFalse(launcher.form().languageChangedBinding().get());
    }

    /** Tests that a launcher without a server of this computer only offers another one. */
    @Test
    public void testClientRoleOffersOnlyAnotherServer() {
        LauncherViewModel launcher = new LauncherViewModel(null, null, ServerTokens.inMemory(), false,
                ClientSettings.defaults(), savedSettings::add, name -> {
                    throw new AssertionError("No client is connected in these tests.");
                }, UI);

        assertFalse(launcher.isOffered(ServerChoice.THIS_COMPUTER));
        assertEquals(ServerChoice.OTHER_SERVER, launcher.form().serverChoiceProperty().get());
        launcher.form().playerNameProperty().set("Alice");
        assertFalse(savedSettings.getLast().joinsOtherServer(), "The role is not the user's choice.");
    }

    /** Tests that the server role offers only this computer, open to the network. */
    @Test
    public void testServerRoleOffersOnlyThisComputer() {
        LauncherViewModel launcher = launcher(true, ClientSettings.defaults().withJoinsOtherServer(true));
        assertFalse(launcher.isOffered(ServerChoice.OTHER_SERVER));
        launcher.form().serverPortProperty().set("1234");
        server.failure = new IOException("The port is in use.");

        launcher.connect();

        assertEquals(List.of("start 1234 open"), server.calls);
    }

    /** Tests that a headless server of the user is the server of this computer. */
    @Test
    public void testJoinsTheHeadlessServer() {
        LauncherViewModel launcher = secondLauncher(new AtomicReference<>(new RunningServer(4711, "secret", false)));

        assertFalse(launcher.startsServer());
        assertEquals("Your server is already running on port 4711. You join it as its host.",
                launcher.thisComputerTextProperty().get());
        launcher.form().serverPortProperty().set("no port");
        assertTrue(launcher.connectEnabledProperty().get(), "The port of a running server is known.");
    }

    /** Tests that the launcher notices when the other window starts or stops its server. */
    @Test
    public void testLooksAgainForTheServer() {
        AtomicReference<RunningServer> running = new AtomicReference<>();
        LauncherViewModel launcher = secondLauncher(running);
        assertTrue(launcher.thisComputerTextProperty().get().contains("hosts no game yet"));
        assertFalse(launcher.connectEnabledProperty().get());
        launcher.form().serverChoiceProperty().set(ServerChoice.OTHER_SERVER);
        assertTrue(launcher.connectEnabledProperty().get());
        launcher.form().serverChoiceProperty().set(ServerChoice.THIS_COMPUTER);

        running.set(new RunningServer(4711, "secret", true));
        launcher.lookForServer();

        assertEquals("Another FreeRails window runs your server on port 4711. You join it as an additional player "
                + "with a name of your own.", launcher.thisComputerTextProperty().get());
        assertTrue(launcher.connectEnabledProperty().get());
    }

    /** Tests that selecting a scenario clears the selected saved game and the other way round. */
    @Test
    public void testScenarioAndSavedGameExcludeEachOther() {
        GameChoice choice = new GameChoice();

        choice.selectedSavedGameProperty().set("saved");
        assertNull(choice.selectedScenarioProperty().get());

        choice.selectedScenarioProperty().set("england");
        assertNull(choice.selectedSavedGameProperty().get());
    }

    /** Tests that the first scenario is chosen, and that only the lists of the latest server count. */
    @Test
    public void testChoiceFollowsTheLatestServer() {
        ObservableList<String> first = FXCollections.observableArrayList("england");
        ObservableList<String> second = FXCollections.observableArrayList();
        ObservableList<String> savedGames = FXCollections.observableArrayList("saved");
        GameChoice choice = new GameChoice();
        choice.follow(first, FXCollections.observableArrayList(), () -> {});
        assertEquals("england", choice.selectedScenarioProperty().get());

        choice.follow(second, savedGames, () -> {});
        first.add("scotland");
        assertEquals(List.of(), choice.scenarios());
        assertNull(choice.selectedScenarioProperty().get());

        choice.selectedSavedGameProperty().set("saved");
        second.add("europe");
        assertEquals("saved", choice.selectedSavedGameProperty().get(), "The user's choice stays.");
        savedGames.clear();
        assertEquals("europe", choice.selectedScenarioProperty().get());
    }

    /** Tests that an invalid port disables connecting and says why, only where the port is used. */
    @Test
    public void testInvalidPortDisablesConnecting() {
        LauncherViewModel launcher = launcher(false, ClientSettings.defaults());

        launcher.form().serverPortProperty().set("70000");

        assertFalse(launcher.connectEnabledProperty().get());
        assertEquals(Messages.text("launcher.invalid_port"), launcher.statusProperty().get());
        assertEquals(MessageKind.ERROR, launcher.statusKindProperty().get());
        launcher.form().serverChoiceProperty().set(ServerChoice.OTHER_SERVER);
        assertTrue(launcher.connectEnabledProperty().get());
        launcher.form().remoteHostProperty().set("");
        assertEquals("Please enter a host name.", launcher.statusProperty().get());

        launcher.form().serverChoiceProperty().set(ServerChoice.THIS_COMPUTER);
        launcher.form().serverPortProperty().set("1234");
        assertTrue(launcher.connectEnabledProperty().get());
        assertEquals("", launcher.statusProperty().get());
        assertEquals(1234, savedSettings.getLast().serverPort());
    }

    /** Tests that an empty player name disables connecting. */
    @Test
    public void testEmptyNameDisablesConnecting() {
        LauncherViewModel launcher = launcher(false, ClientSettings.defaults());

        launcher.form().playerNameProperty().set("");

        assertFalse(launcher.connectEnabledProperty().get());
        assertEquals("Please set a name for your player.", launcher.statusProperty().get());
    }

    /** Tests that a server that cannot be started is reported, and that the user can try again. */
    @Test
    public void testFailedStartIsReported() {
        LauncherViewModel launcher = launcher(false, ClientSettings.defaults());
        launcher.form().serverPortProperty().set("1234");
        server.failure = new IOException("The port is in use.");

        launcher.connect();

        assertEquals(List.of("start 1234"), server.calls);
        assertEquals(Step.CONNECT, launcher.currentStepProperty().get());
        assertEquals("The port is in use.", launcher.statusProperty().get());
        assertEquals(MessageKind.WARNING, launcher.statusKindProperty().get());
        assertFalse(launcher.busyProperty().get());
        assertFalse(launcher.finishedProperty().get());
        assertTrue(launcher.connectEnabledProperty().get());
    }

    /** Records what is asked of the local server. */
    private static final class FakeServer implements LocalServer {

        private final List<String> calls = new ArrayList<>();
        private Exception failure;

        @Override
        public CompletableFuture<Started> start(int port, boolean openToNetwork) {
            calls.add("start " + port + (openToNetwork ? " open" : ""));
            return failure == null ? CompletableFuture.completedFuture(new Started(port, "token"))
                    : CompletableFuture.failedFuture(failure);
        }

        @Override
        public CompletableFuture<Void> stop() {
            calls.add("stop");
            return CompletableFuture.completedFuture(null);
        }
    }
}
