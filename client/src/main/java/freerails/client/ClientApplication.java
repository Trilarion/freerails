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

import freerails.client.i18n.Messages;
import freerails.client.settings.ClientSettings;
import freerails.client.settings.Language;
import freerails.client.settings.ServerTokens;
import freerails.client.settings.SettingsStore;
import freerails.client.service.host.LocalServer;
import freerails.client.service.host.RunningServer;
import freerails.client.audio.ClipSoundService;
import freerails.client.audio.SoundService;
import freerails.client.view.launcher.LauncherApplication;
import freerails.client.runtime.GameClient;
import freerails.client.view.FxUiExecutor;
import freerails.client.viewmodel.ProgramInfo;
import freerails.client.viewmodel.game.GameViewModel;
import freerails.client.viewmodel.launcher.LauncherViewModel;
import freerails.client.viewmodel.map.GameOptions;

import java.util.function.Function;
import java.util.function.Supplier;
import org.tinylog.Logger;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Composition root of the client: loads the user's settings, chooses the language, starts the launcher,
 * and saves the settings when the client starts and stops.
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
     * @param tokensFile the file the server tokens are loaded from and saved to
     * @param program what the user can read about the program
     */
    public static void launch(LocalServer localServer, Supplier<Optional<RunningServer>> runningServer,
                              boolean serverRole, Path settingsFile, Path tokensFile, ProgramInfo program) {
        Objects.requireNonNull(settingsFile, "settingsFile");
        SettingsStore.Loaded loaded = SettingsStore.loadOrDefaults(settingsFile);
        AtomicReference<ClientSettings> settings = new AtomicReference<>(loaded.settings());
        useLanguage(settings.get().language());
        Runnable save = () -> {
            if (loaded.canSave()) {
                SettingsStore.save(settingsFile, settings.get());
            }
        };
        ServerTokens tokens = ServerTokens.load(tokensFile);
        SoundService soundService = new ClipSoundService();
        Function<String, GameViewModel> games = playerName -> new GameViewModel(
                new GameClient(playerName, soundService), GameOptions.keptIn(settings), FxUiExecutor.INSTANCE);
        LauncherApplication.launch(program,
                () -> {
                    LauncherViewModel launcher = new LauncherViewModel(localServer, runningServer, tokens, serverRole,
                            settings.get(),
                            // The launcher does not change the choices of the game's options menu.
                            changed -> settings.updateAndGet(old -> changed.withPlaySounds(old.playSounds())
                                    .withFullScreen(old.fullScreen()).withMapStyle(old.mapStyle())),
                            games, FxUiExecutor.INSTANCE);
                    launcher.reportSettingsProblem(loaded);
                    return launcher;
                },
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
     * Uses a language for the texts of the application and, before JavaFX starts, for its own texts,
     * such as those of the buttons of dialogs, and for the formats of numbers.
     *
     * @param language the language the user chose
     */
    private static void useLanguage(Language language) {
        Locale locale = language.localeFor(Locale.getDefault());
        if (!locale.equals(Locale.getDefault())) {
            Locale.setDefault(locale);
        }
        Messages.use(locale);
    }
}
