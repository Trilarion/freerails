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

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;
import org.tinylog.Logger;

import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;

/**
 * The tokens servers gave this user, by server address. A server gives a user a token at their
 * first log-on and knows the user by it; presenting it at a later log-on makes the user the same
 * one again, with their seat, also after the connection was lost completely. A token is only good
 * for the server that gave it, so each is kept with that server's address. The file is readable by
 * its owner only where the platform lets it be.
 */
public final class ServerTokens {

    private static final Type MAP_TYPE = new TypeToken<TreeMap<String, String>>() { }.getType();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final Path file;
    private final Map<String, String> tokens = new TreeMap<>();

    private ServerTokens(Path file) {
        this.file = file;
    }

    /**
     * Creates tokens that are not kept after the program ends, for tests and clients that need no
     * memory.
     *
     * @return the tokens, empty
     */
    public static ServerTokens inMemory() {
        return new ServerTokens(null);
    }

    /**
     * Loads the tokens from a file. A file that is missing or cannot be read gives no tokens: the
     * user then logs on as a new user.
     *
     * @param file the file; it is written whenever a token is kept
     * @return the tokens
     */
    public static ServerTokens load(Path file) {
        ServerTokens result = new ServerTokens(Objects.requireNonNull(file, "file"));
        if (Files.exists(file)) {
            try {
                Map<String, String> stored = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), MAP_TYPE);
                if (stored != null) {
                    result.tokens.putAll(stored);
                }
            } catch (IOException | JsonParseException e) {
                Logger.tag("ServerTokens").warn(e, "Could not read the server tokens; starting without them.");
            }
        }
        return result;
    }

    /**
     * Returns the token a server gave this user.
     *
     * @param host the server's host name or address
     * @param port the server's port
     * @return the token, or empty if the user has none for that server
     */
    public synchronized Optional<String> get(String host, int port) {
        return Optional.ofNullable(tokens.get(key(host, port)));
    }

    /**
     * Keeps the token a server gave this user, and writes the file.
     *
     * @param host the server's host name or address
     * @param port the server's port
     * @param token the token
     */
    public synchronized void put(String host, int port, String token) {
        Objects.requireNonNull(token, "token");
        if (token.equals(tokens.put(key(host, port), token))) {
            return;
        }
        if (file == null) {
            return;
        }
        try {
            Path folder = file.toAbsolutePath().getParent();
            if (folder != null) {
                Files.createDirectories(folder);
            }
            if (!Files.exists(file)) {
                Files.createFile(file);
                file.toFile().setReadable(false, false);
                file.toFile().setReadable(true, true);
                file.toFile().setWritable(false, false);
                file.toFile().setWritable(true, true);
            }
            Files.writeString(file, GSON.toJson(tokens, MAP_TYPE), StandardCharsets.UTF_8);
        } catch (IOException e) {
            Logger.tag("ServerTokens").warn(e, "Could not write the server tokens.");
        }
    }

    private static String key(String host, int port) {
        return host.strip().toLowerCase(Locale.ROOT) + ':' + port;
    }
}
