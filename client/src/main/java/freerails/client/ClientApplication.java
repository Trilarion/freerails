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

package freerails.client;

import freerails.client.settings.ClientSettings;
import freerails.client.settings.ServerTokens;
import freerails.client.settings.SettingsStore;
import freerails.client.service.host.LocalServer;
import freerails.client.service.host.RunningServer;
import freerails.client.audio.ClipSoundService;
import freerails.client.audio.SoundService;
import freerails.client.view.launcher.LauncherApplication;
import freerails.client.runtime.GameClient;
import freerails.client.view.FxUiExecutor;
import freerails.client.viewmodel.game.GameViewModel;
import freerails.client.viewmodel.launcher.LauncherViewModel;
import freerails.client.viewmodel.map.GameOptions;

import java.util.function.Function;
import java.util.function.Supplier;
import org.tinylog.Logger;
import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Composition root of the client: loads the user's settings, starts the launcher, and saves
 * the settings when the client starts and stops.
 */
public final class ClientApplication {

    /** Prevents construction of this entry point. */
    private ClientApplication() {}

    /**
     * Loads the settings and shows the launcher. Returns when the JavaFX application exits.
     *
     * @param localServer starts and stops the user's own server, or {@code null} if this process may
     *                    not run one
     * @param runningServer looks up the server another process of the user runs, which the launcher
     *                      joins as the server of this computer, or {@code null} if there is none
     * @param serverRole whether the application was started to run a server: it offers no other
     *                   server, and the user plays only if they choose to
     * @param settingsFile the file the settings are loaded from and saved to
     */
    public static void launch(LocalServer localServer, Supplier<Optional<RunningServer>> runningServer,
                              boolean serverRole, Path settingsFile) {
        Objects.requireNonNull(settingsFile, "settingsFile");
        AtomicReference<ClientSettings> settings = new AtomicReference<>(SettingsStore.load(settingsFile));
        Runnable save = () -> SettingsStore.save(settingsFile, settings.get());
        ServerTokens tokens = ServerTokens.load(settingsFile.resolveSibling("server-tokens.json"));
        SoundService soundService = new ClipSoundService();
        Function<String, GameViewModel> games = playerName -> new GameViewModel(
                new GameClient(playerName, soundService), gameOptions(settings), FxUiExecutor.INSTANCE);
        LauncherApplication.launch(
                () -> new LauncherViewModel(localServer, runningServer, tokens, serverRole, settings.get(),
                        // The launcher does not change the choices of the game's options menu.
                        changed -> settings.updateAndGet(old -> changed.withPlaySounds(old.playSounds())
                                .withFullScreen(old.fullScreen())),
                        games, FxUiExecutor.INSTANCE),
                () -> {
                    if (!serverRole) {
                        Logger.tag("ClientApplication").info("Client started.");
                    }
                    save.run();
                },
                () -> {
                    soundService.close();
                    save.run();
                });
    }

    /**
     * Creates the options of a game from the settings, which keep the user's changes.
     *
     * @param settings the settings
     * @return the options
     */
    private static GameOptions gameOptions(AtomicReference<ClientSettings> settings) {
        GameOptions options = new GameOptions();
        options.playSoundsProperty().set(settings.get().playSounds());
        options.fullScreenProperty().set(settings.get().fullScreen());
        options.playSoundsProperty().addListener((observable, oldValue, newValue) ->
                settings.updateAndGet(old -> old.withPlaySounds(newValue)));
        options.fullScreenProperty().addListener((observable, oldValue, newValue) ->
                settings.updateAndGet(old -> old.withFullScreen(newValue)));
        return options;
    }
}
