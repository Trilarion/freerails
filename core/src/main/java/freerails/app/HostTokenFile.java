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
import java.util.Optional;
import java.util.Set;

/**
 * The host token of a server that runs on this computer, and the file that hands it to other
 * processes of the same user. A server makes a new token whenever it starts. The server only knows
 * the token; the file is just how a client on the same computer, such as the launcher of another
 * process, can learn it, like an operator would read it on the server's machine. The file is
 * readable by its owner only, named by the port, and removed when the server stops.
 */
final class HostTokenFile {

    private static final int TOKEN_BYTES = 32;
    private static final SecureRandom RANDOM = new SecureRandom();

    /** Prevents construction of this utility class. */
    private HostTokenFile() {}

    /**
     * Makes a new random token.
     *
     * @return the token, as 64 hexadecimal digits
     */
    static String generate() {
        byte[] bytes = new byte[TOKEN_BYTES];
        RANDOM.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }

    /**
     * Returns the file that holds the token of the server on a port.
     *
     * @param folder the folder of the files
     * @param port the port the server listens on
     * @return the file
     */
    static Path fileFor(Path folder, int port) {
        return folder.resolve("host-token-" + port);
    }

    /**
     * Writes the token of the server on a port, replacing the file of an earlier server. The file is
     * readable by its owner only before it holds the token.
     *
     * @param folder the folder of the files
     * @param port the port the server listens on
     * @param token the token
     * @throws IOException if the file cannot be written
     */
    static void write(Path folder, int port, String token) throws IOException {
        Path target = fileFor(folder, port);
        Path temporary = Files.createTempFile(folder, "host-token", ".tmp");
        try {
            restrictToOwner(temporary);
            Files.writeString(temporary, token, StandardCharsets.UTF_8);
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
     * Reads the token of the server on a port.
     *
     * @param folder the folder of the files
     * @param port the port the server listens on
     * @return the token, or empty if there is no file or it cannot be read
     */
    static Optional<String> read(Path folder, int port) {
        try {
            return Optional.of(Files.readString(fileFor(folder, port), StandardCharsets.UTF_8).strip());
        } catch (IOException e) {
            return Optional.empty();
        }
    }

    /**
     * Removes the file of the server on a port, if there is one.
     *
     * @param folder the folder of the files
     * @param port the port the server listened on
     */
    static void delete(Path folder, int port) {
        try {
            Files.deleteIfExists(fileFor(folder, port));
        } catch (IOException e) {
            Logger.tag("HostTokenFile").warn(e, "Could not remove the host token file.");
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
