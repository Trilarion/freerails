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
import freerails.client.viewmodel.launcher.LaunchMode;
import freerails.client.service.host.LocalServer;
import freerails.client.audio.ClipSoundService;
import freerails.client.audio.SoundService;
import freerails.client.view.launcher.LauncherApplication;
import freerails.client.runtime.GameClient;
import freerails.client.view.FxUiExecutor;
import freerails.client.viewmodel.game.GameViewModel;
import freerails.client.viewmodel.launcher.LauncherViewModel;

import java.util.function.Function;
import org.tinylog.Logger;
import java.nio.file.Path;
import java.util.Objects;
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
     * @param localServer the local host operations, or {@code null} for a client-only role
     * @param forcedMode the launch mode required by the application role, or {@code null}
     * @param allowServerOnly whether the server-only launch mode is available
     * @param settingsFile the file the settings are loaded from and saved to
     */
    public static void launch(LocalServer localServer, LaunchMode forcedMode,
                              boolean allowServerOnly, Path settingsFile) {
        Objects.requireNonNull(settingsFile, "settingsFile");
        AtomicReference<ClientSettings> settings = new AtomicReference<>(SettingsStore.load(settingsFile));
        Runnable save = () -> SettingsStore.save(settingsFile, settings.get());
        ServerTokens tokens = ServerTokens.load(settingsFile.resolveSibling("server-tokens.json"));
        SoundService soundService =
                forcedMode == LaunchMode.SERVER_ONLY ? SoundService.SILENT : new ClipSoundService();
        Function<String, GameViewModel> games = playerName -> new GameViewModel(
                new GameClient(playerName, soundService), settings.get().playSounds(),
                sounds -> settings.updateAndGet(old -> old.withPlaySounds(sounds)), FxUiExecutor.INSTANCE);
        LauncherApplication.launch(
                () -> new LauncherViewModel(localServer, tokens, forcedMode, allowServerOnly, settings.get(),
                        // The launcher does not change the sound choice, which the game does.
                        changed -> settings.updateAndGet(old -> changed.withPlaySounds(old.playSounds())),
                        games, FxUiExecutor.INSTANCE),
                () -> {
                    if (forcedMode != LaunchMode.SERVER_ONLY) {
                        Logger.tag("ClientApplication").info("Client started.");
                    }
                    save.run();
                },
                () -> {
                    soundService.close();
                    save.run();
                });
    }
}
