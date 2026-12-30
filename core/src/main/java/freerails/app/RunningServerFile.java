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

import org.tinylog.Logger;

import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.AclEntry;
import java.nio.file.attribute.AclEntryPermission;
import java.nio.file.attribute.AclEntryType;
import java.nio.file.attribute.AclFileAttributeView;
import java.nio.file.attribute.PosixFilePermissions;
import java.nio.file.attribute.UserPrincipal;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Properties;
import java.util.Set;

/**
 * The file that tells other processes of the same user about the server that runs on this
 * computer: its port and its host token. A server makes a new token whenever it starts. The server
 * only knows the token; the file is just how a client on the same computer, such as the launcher of
 * another process, can learn it, like an operator would read it on the server's machine. The file
 * is readable by its owner only and removed when the server stops. Only one server runs for the
 * user (see {@link ServerRunner#tryAcquireServerLock(Path)}), so there is only one file; whoever takes
 * the lock removes a file that a crashed server left behind.
 */
public final class RunningServerFile {

    /** The name of the file. */
    static final String FILE_NAME = "running-server";

    private static final String PORT = "port";
    private static final String HOST_TOKEN = "hostToken";
    private static final String INSIDE_APPLICATION = "insideApplication";
    private static final int TOKEN_BYTES = 32;
    private static final SecureRandom RANDOM = new SecureRandom();

    /**
     * What the file says about the server.
     *
     * @param port the port the server listens on
     * @param hostToken the secret that makes a user the server's host
     * @param insideApplication whether the server runs inside the desktop application, whose user is
     *                          its host, and not as a headless server
     */
    public record Content(int port, String hostToken, boolean insideApplication) {

        /**
         * Creates the content.
         *
         * @throws NullPointerException if {@code hostToken} is null
         */
        public Content {
            Objects.requireNonNull(hostToken, "hostToken");
        }

        /**
         * Leaves out the token, so that it does not reach a log.
         *
         * @return the text
         */
        @Override
        public String toString() {
            return "Content[port=" + port + ", insideApplication=" + insideApplication + ']';
        }
    }

    /** Prevents construction of this utility class. */
    private RunningServerFile() {}

    /**
     * Makes a new random host token.
     *
     * @return the token, as 64 hexadecimal digits
     */
    static String generateToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        RANDOM.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }

    /**
     * Returns the file in a folder.
     *
     * @param folder the folder
     * @return the file
     */
    static Path fileIn(Path folder) {
        return folder.resolve(FILE_NAME);
    }

    /**
     * Writes the file, replacing the one of an earlier server. The file is readable by its owner only
     * before it holds the token.
     *
     * @param folder the folder of the file
     * @param content what the file says
     * @throws IOException if the file cannot be written
     */
    static void write(Path folder, Content content) throws IOException {
        Properties properties = new Properties();
        properties.setProperty(PORT, Integer.toString(content.port()));
        properties.setProperty(HOST_TOKEN, content.hostToken());
        properties.setProperty(INSIDE_APPLICATION, Boolean.toString(content.insideApplication()));
        StringWriter text = new StringWriter();
        properties.store(text, "The running FreeRails server. Keep the host token secret.");
        Path target = fileIn(folder);
        Path temporary = Files.createTempFile(folder, FILE_NAME, ".tmp");
        try {
            restrictToOwner(temporary);
            Files.writeString(temporary, text.toString(), StandardCharsets.UTF_8);
            try {
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    /**
     * Reads the file.
     *
     * @param folder the folder of the file
     * @return what it says, or empty if there is no file or it cannot be read
     */
    public static Optional<Content> read(Path folder) {
        Properties properties = new Properties();
        try {
            properties.load(new StringReader(Files.readString(fileIn(folder), StandardCharsets.UTF_8)));
            int port = Integer.parseInt(properties.getProperty(PORT, ""));
            String token = properties.getProperty(HOST_TOKEN);
            if (token == null || port < 1 || port > 65535) {
                return Optional.empty();
            }
            return Optional.of(new Content(port, token,
                    Boolean.parseBoolean(properties.getProperty(INSIDE_APPLICATION))));
        } catch (IOException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    /**
     * Removes the file, if there is one.
     *
     * @param folder the folder of the file
     */
    static void delete(Path folder) {
        try {
            Files.deleteIfExists(fileIn(folder));
        } catch (IOException e) {
            Logger.tag("RunningServerFile").warn(e, "Could not remove the file of the running server.");
        }
    }

    /**
     * Lets only the owner access a file.
     *
     * @param file the file
     * @throws IOException if the permissions cannot be set
     */
    private static void restrictToOwner(Path file) throws IOException {
        Set<String> views = file.getFileSystem().supportedFileAttributeViews();
        if (views.contains("posix")) {
            Files.setPosixFilePermissions(file, PosixFilePermissions.fromString("rw-------"));
        } else if (views.contains("acl")) {
            AclFileAttributeView view = Files.getFileAttributeView(file, AclFileAttributeView.class);
            UserPrincipal owner = Files.getOwner(file);
            view.setAcl(List.of(AclEntry.newBuilder()
                    .setType(AclEntryType.ALLOW)
                    .setPrincipal(owner)
                    .setPermissions(Set.of(AclEntryPermission.values()))
                    .build()));
        } else {
            throw new IOException("Cannot restrict the file to its owner on this file system.");
        }
    }
}
