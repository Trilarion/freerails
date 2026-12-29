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

package freerails.client.settings;

import com.google.gson.FieldNamingStrategy;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import freerails.util.io.FileUtils;
import freerails.util.json.JsonFiles;
import org.tinylog.Logger;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Objects;

/**
 * Loads and saves {@link ClientSettings} as JSON. The JSON keys are fixed so that settings
 * files written by older versions still load.
 */
public final class SettingsStore {

    /** JSON key of each record component. */
    private static final Map<String, String> KEYS = Map.of(
            "playerName", "NAME",
            "fullScreen", "MAINWINDOW_FULLSCREEN",
            "playSounds", "PLAY_SOUNDS",
            "serverHost", "IP",
            "serverPort", "PORT",
            "joinsOtherServer", "JOIN_OTHER_SERVER",
            "mapStyle", "MAP_STYLE",
            "language", "LANGUAGE");

    private static final FieldNamingStrategy NAMING =
            field -> Objects.requireNonNull(KEYS.get(field.getName()), field.getName());

    private static final Gson GSON = new GsonBuilder()
            .setFieldNamingStrategy(NAMING)
            .serializeNulls()
            .setPrettyPrinting()
            .create();

    /** What was wrong with the settings file when the application started. */
    public enum Problem {
        /** Nothing: the file was read, or there is none yet. */
        NONE,
        /** The content is damaged. The file was renamed, so that a new one can be saved. */
        DAMAGED,
        /** The file cannot be read or renamed. It must not be overwritten. */
        UNUSABLE
    }

    /**
     * The settings the application starts with.
     *
     * @param settings the settings, which are the defaults if there was a problem
     * @param problem the problem with the file
     * @param keptAs the new name of a damaged file, otherwise {@code null}
     */
    public record Loaded(ClientSettings settings, Problem problem, String keptAs) {

        /**
         * Returns whether settings may be saved to the file.
         *
         * @return false if that would overwrite a file that could not be read
         */
        public boolean canSave() {
            return problem != Problem.UNUSABLE;
        }
    }

    /** Prevents construction of this utility class. */
    private SettingsStore() {}

    /**
     * Loads the settings when the application starts. Unlike {@link #load(Path)} it never fails: if the
     * file cannot be used, it gives the defaults, logs the reason, and keeps the file. A damaged file
     * is renamed.
     *
     * @param file the file to read
     * @return the settings and the problem with the file, if there was one
     */
    public static Loaded loadOrDefaults(Path file) {
        try {
            return new Loaded(load(file), Problem.NONE, null);
        } catch (UncheckedIOException e) {
            Logger.tag("SettingsStore").warn(e, "Could not read the settings; starting with the defaults.");
        } catch (RuntimeException e) {
            // Besides JsonParseException, Gson passes on what the settings throw for invalid values.
            Logger.tag("SettingsStore").warn(e, "The settings are damaged; starting with the defaults.");
            try {
                return new Loaded(ClientSettings.defaults(), Problem.DAMAGED, setAside(file));
            } catch (IOException moveFailure) {
                Logger.tag("SettingsStore").warn(moveFailure, "Could not rename the damaged settings file.");
            }
        }
        return new Loaded(ClientSettings.defaults(), Problem.UNUSABLE, null);
    }

    /**
     * Renames a damaged file. Files that were renamed earlier are kept.
     *
     * @param file the damaged file
     * @return the new name
     * @throws IOException if the file cannot be renamed
     */
    private static String setAside(Path file) throws IOException {
        String name = file.getFileName() + ".damaged";
        Path target = file.resolveSibling(name);
        for (int number = 2; Files.exists(target); number++) {
            target = file.resolveSibling(name + number);
        }
        Files.move(file, target);
        return target.getFileName().toString();
    }

    /**
     * Loads settings from a JSON file. Settings that the file lacks or sets to null take
     * their default values, and a missing file gives the defaults.
     *
     * @param file the file to read
     * @return the loaded settings
     * @throws UncheckedIOException if the file exists but cannot be read
     * @throws JsonParseException if the file is not a JSON object of settings
     */
    public static ClientSettings load(Path file) {
        Objects.requireNonNull(file, "file");
        if (!Files.exists(file)) {
            return ClientSettings.defaults();
        }
        try {
            return JsonFiles.loadWithDefaults(GSON, file.toFile(), ClientSettings.defaults());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * Saves settings to a JSON file, creating missing parent folders.
     *
     * @param file the file to write
     * @param settings the settings to save
     * @throws UncheckedIOException if the file cannot be written
     */
    public static void save(Path file, ClientSettings settings) {
        Objects.requireNonNull(file, "file");
        Objects.requireNonNull(settings, "settings");
        try {
            FileUtils.writeReplacing(file, temporary -> JsonFiles.save(GSON, temporary.toFile(), settings));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
