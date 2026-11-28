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

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.apache.commons.io.FileUtils;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

/**
 * Holds the user's settings and the locations of the user's FreeRails files.
 *
 * <p>All files live in the user data folder. The settings themselves are kept in memory and
 * written to the settings file as JSON. The JSON keys are fixed so that settings files written
 * by older versions still load.
 */
public final class Settings {

    /** Folder containing all user-specific FreeRails files. */
    public static final File USER_FOLDER = new File(System.getProperty("user.home"), "FreeRails User Data");
    /** File the settings are saved to. */
    public static final File SETTINGS_FILE = new File(USER_FOLDER, "Freerails.options");
    /** File the application log is written to. */
    public static final File LOG_FILE = new File(USER_FOLDER, "freerails.log");
    /** Folder saved games are stored in. */
    public static final File SAVE_GAME_FOLDER = USER_FOLDER;

    private static final String KEY_NAME = "NAME";
    private static final String KEY_FULL_SCREEN = "MAINWINDOW_FULLSCREEN";
    private static final String KEY_SOUNDTRACK_MUTE = "SOUNDTRACK_MUTE";
    private static final String KEY_IP = "IP";
    private static final String KEY_PORT = "PORT";

    /** Player name. */
    public static String name;
    /** Whether the game window starts in full-screen mode. */
    public static boolean fullScreen;
    /** Whether the soundtrack is muted. */
    public static boolean soundtrackMute;
    /** Host of the remote server to join. */
    public static String ip;
    /** Port to host on or to join. */
    public static int port;

    static {
        reset();
    }

    /** Prevents construction of this settings holder. */
    private Settings() {}

    /** Restores the default value of every setting. */
    public static void reset() {
        name = System.getProperty("user.name");
        fullScreen = false;
        soundtrackMute = false;
        ip = "127.0.0.1";
        port = 55000;
    }

    /**
     * Creates the user data folder if it does not exist.
     *
     * @throws IllegalStateException if the folder cannot be created
     */
    public static void createUserFolder() {
        if (!USER_FOLDER.exists() && !USER_FOLDER.mkdirs()) {
            throw new IllegalStateException("Could not create user data folder: " + USER_FOLDER);
        }
    }

    /**
     * Loads the settings from the settings file if it exists. Settings missing from the file
     * keep their current values.
     */
    public static void load() {
        if (SETTINGS_FILE.exists()) {
            load(SETTINGS_FILE);
        }
    }

    /**
     * Loads the settings from a JSON file. Settings missing from the file keep their current
     * values.
     *
     * @param file the file to read
     * @throws UncheckedIOException if the file cannot be read
     */
    public static void load(File file) {
        Objects.requireNonNull(file, "file");
        String json;
        try {
            json = FileUtils.readFileToString(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        JsonObject values = JsonParser.parseString(json).getAsJsonObject();
        if (values.has(KEY_NAME) && !values.get(KEY_NAME).isJsonNull()) {
            name = values.get(KEY_NAME).getAsString();
        }
        if (values.has(KEY_FULL_SCREEN) && !values.get(KEY_FULL_SCREEN).isJsonNull()) {
            fullScreen = values.get(KEY_FULL_SCREEN).getAsBoolean();
        }
        if (values.has(KEY_SOUNDTRACK_MUTE) && !values.get(KEY_SOUNDTRACK_MUTE).isJsonNull()) {
            soundtrackMute = values.get(KEY_SOUNDTRACK_MUTE).getAsBoolean();
        }
        if (values.has(KEY_IP) && !values.get(KEY_IP).isJsonNull()) {
            ip = values.get(KEY_IP).getAsString();
        }
        if (values.has(KEY_PORT) && !values.get(KEY_PORT).isJsonNull()) {
            port = values.get(KEY_PORT).getAsInt();
        }
    }

    /** Saves the settings to the settings file. */
    public static void save() {
        save(SETTINGS_FILE);
    }

    /**
     * Saves the settings to a JSON file.
     *
     * @param file the file to write
     * @throws UncheckedIOException if the file cannot be written
     */
    public static void save(File file) {
        Objects.requireNonNull(file, "file");
        JsonObject values = new JsonObject();
        values.addProperty(KEY_NAME, name);
        values.addProperty(KEY_FULL_SCREEN, fullScreen);
        values.addProperty(KEY_SOUNDTRACK_MUTE, soundtrackMute);
        values.addProperty(KEY_IP, ip);
        values.addProperty(KEY_PORT, port);
        Gson gson = new GsonBuilder().serializeNulls().setPrettyPrinting().create();
        try {
            FileUtils.writeStringToFile(file, gson.toJson(values), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
