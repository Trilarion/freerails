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

/**
 * Locates the user's FreeRails folder, which holds the settings file, the log file and the
 * saved games.
 */
public final class UserDataFolder {

    /** Folder containing all user-specific FreeRails files. */
    public static final Path FOLDER = Path.of(System.getProperty("user.home"), "FreeRails User Data");
    /** File the client settings are saved to. */
    public static final Path SETTINGS_FILE = FOLDER.resolve("Freerails.options");
    /** Lock file that lets only one server run for the user at a time. */
    public static final Path SERVER_LOCK_FILE = FOLDER.resolve("server.lock");
    /** File the application log is written to. */
    public static final Path LOG_FILE = FOLDER.resolve("freerails.log");

    /** Prevents construction of this utility class. */
    private UserDataFolder() {}

    /**
     * Creates the user data folder if it does not exist.
     *
     * @throws IllegalStateException if the folder cannot be created
     */
    public static void create() {
        try {
            Files.createDirectories(FOLDER);
        } catch (IOException e) {
            throw new IllegalStateException("Could not create user data folder: " + FOLDER, e);
        }
    }
}
