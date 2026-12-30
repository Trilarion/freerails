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
import freerails.util.io.FileUtils;
import freerails.util.json.JsonFiles;
import org.tinylog.Logger;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

/**
 * The tokens servers gave this user, by server address. A server gives a user a token at their
 * first log-on and knows the user by it; presenting it at a later log-on makes the user the same
 * one again, with their seat, also after the connection was lost completely. A token is only good
 * for the server that gave it, so each is kept with that server's address. The file is readable by
 * its owner only where the platform lets it be.
 */
public final class ServerTokens {

    /** The version of the format of the file. */
    private static final int FORMAT_VERSION = 1;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Set<PosixFilePermission> OWNER_ONLY = PosixFilePermissions.fromString("rw-------");

    private final Path file;
    private final Map<String, String> tokens = new TreeMap<>();

    private ServerTokens(Path file) {
        this.file = file;
    }

    /**
     * The content of the file.
     *
     * @param version the version of the format; 0 if the file has none
     * @param tokens the tokens by server address
     */
    private record Content(int version, Map<String, String> tokens) {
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
     * user then logs on as a new user. A file with another version of the format is left alone, so
     * the tokens are not kept after the program ends.
     *
     * @param file the file; it is written whenever a token is kept
     * @return the tokens
     */
    public static ServerTokens load(Path file) {
        ServerTokens result = new ServerTokens(Objects.requireNonNull(file, "file"));
        if (Files.exists(file)) {
            try {
                Content content = JsonFiles.load(GSON, file.toFile(), Content.class);
                if (content == null || content.version() == 0 || content.tokens() == null) {
                    throw new JsonParseException("Expected the version of the format and the tokens.");
                }
                if (content.version() != FORMAT_VERSION) {
                    Logger.tag("ServerTokens").warn("The server tokens have version {} of the format; this program "
                            + "reads version {}. Starting without them.", content.version(), FORMAT_VERSION);
                    return inMemory();
                }
                result.tokens.putAll(content.tokens());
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
                createForOwner(file);
            }
            FileUtils.writeReplacing(file, temporary -> JsonFiles.save(GSON, temporary.toFile(),
                    new Content(FORMAT_VERSION, tokens)));
        } catch (IOException e) {
            Logger.tag("ServerTokens").warn(e, "Could not write the server tokens.");
        }
    }

    private static String key(String host, int port) {
        return host.strip().toLowerCase(Locale.ROOT) + ':' + port;
    }

    /**
     * Creates an empty file that only its owner can read and write, where the file system has such
     * permissions.
     *
     * @param file the file
     * @throws IOException if the file cannot be created
     */
    private static void createForOwner(Path file) throws IOException {
        if (file.getFileSystem().supportedFileAttributeViews().contains("posix")) {
            Files.createFile(file, PosixFilePermissions.asFileAttribute(OWNER_ONLY));
        } else {
            Files.createFile(file);
        }
    }
}
