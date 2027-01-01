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

package freerails.app;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * The folders of the user's files. This is the only place that decides where they are: in the
 * standard folders of the operating system, or all in one folder that the user chose.
 *
 * @param settings the folder of the settings and the server tokens
 * @param games the folder of the saved games
 * @param state the folder of the files that matter only while a server runs: its lock and the file
 *              about it, see {@link RunningServerFile}
 * @param log the folder of the log
 */
public record UserFolders(Path settings, Path games, Path state, Path log) {

    private static final String NAME = "FreeRails";
    /** Not {@link #NAME}: the installer puts the program there, and removing it deletes that folder. */
    private static final String WINDOWS_NAME = "FreeRails User Data";
    private static final String LINUX_NAME = "freerails";

    /**
     * Creates the folders' description, not the folders.
     *
     * @throws NullPointerException if any argument is null
     */
    public UserFolders {
        Objects.requireNonNull(settings, "settings");
        Objects.requireNonNull(games, "games");
        Objects.requireNonNull(state, "state");
        Objects.requireNonNull(log, "log");
    }

    /**
     * Chooses the folders.
     *
     * @param dataFolder the folder the user chose for everything, or {@code null} for the standard
     *                   folders of the operating system
     * @return the folders
     */
    public static UserFolders choose(Path dataFolder) {
        return dataFolder == null
                ? standard(System.getProperty("os.name"), System.getenv(), Path.of(System.getProperty("user.home")))
                : new UserFolders(dataFolder, dataFolder, dataFolder, dataFolder);
    }

    /**
     * Returns the standard folders of an operating system.
     *
     * @param system the name of the operating system, as in the system property {@code os.name}
     * @param environment the environment variables
     * @param home the user's home folder
     * @return the folders
     */
    static UserFolders standard(String system, Map<String, String> environment, Path home) {
        String name = system.toLowerCase(Locale.ROOT);
        if (name.startsWith("windows")) {
            Path folder = folder(environment, "LOCALAPPDATA", home.resolve("AppData").resolve("Local"))
                    .resolve(WINDOWS_NAME);
            return new UserFolders(folder, folder, folder, folder);
        }
        if (name.startsWith("mac")) {
            Path library = home.resolve("Library");
            Path folder = library.resolve("Application Support").resolve(NAME);
            return new UserFolders(folder, folder, folder, library.resolve("Logs").resolve(NAME));
        }
        Path local = home.resolve(".local");
        Path state = folder(environment, "XDG_STATE_HOME", local.resolve("state")).resolve(LINUX_NAME);
        return new UserFolders(
                folder(environment, "XDG_CONFIG_HOME", home.resolve(".config")).resolve(LINUX_NAME),
                folder(environment, "XDG_DATA_HOME", local.resolve("share")).resolve(LINUX_NAME),
                state, state);
    }

    /** Returns the folder a variable names. The XDG specification says to ignore relative paths. */
    private static Path folder(Map<String, String> environment, String variable, Path otherwise) {
        String value = environment.get(variable);
        return value != null && !value.isBlank() && Path.of(value).isAbsolute() ? Path.of(value) : otherwise;
    }

    /**
     * Reads the value of the option {@code --data-folder}.
     *
     * @param value the value
     * @return the folder, as an absolute path
     * @throws IllegalArgumentException if the value is blank, another option, or no path
     */
    public static Path parseDataFolder(String value) {
        if (value.isBlank() || value.startsWith("--")) {
            throw new IllegalArgumentException("Not a folder: " + value);
        }
        return Path.of(value).toAbsolutePath().normalize();
    }

    /**
     * Returns the file of the client settings.
     *
     * @return the path
     */
    public Path settingsFile() {
        return settings.resolve("settings.json");
    }

    /**
     * Returns the file of the tokens that servers gave the user.
     *
     * @return the path
     */
    public Path serverTokensFile() {
        return settings.resolve("server-tokens.json");
    }

    /**
     * Returns the lock file that lets only one server run at a time with these folders.
     *
     * @return the path
     */
    public Path serverLockFile() {
        return state.resolve("server.lock");
    }

    /**
     * Returns the log file.
     *
     * @return the path
     */
    public Path logFile() {
        return log.resolve("freerails.log");
    }

    /**
     * Creates the folders that do not exist.
     *
     * @throws IllegalStateException if a folder cannot be created
     */
    public void create() {
        for (Path folder : List.of(settings, games, state, log)) {
            try {
                Files.createDirectories(folder);
            } catch (IOException e) {
                throw new IllegalStateException("Could not create the folder " + folder, e);
            }
        }
    }
}
