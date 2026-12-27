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

package freerails.client.viewmodel.game;

import java.net.URI;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.CodeSource;
import java.util.Optional;

/**
 * Finds the player manual, HTML pages that are distributed next to the jars and not in them.
 */
final class Manual {

    /** The system property with the folder of the manual, where it is not next to the jars. */
    static final String FOLDER_PROPERTY = "freerails.manual";

    private Manual() {
    }

    /**
     * Finds the first page of the manual of this installation.
     *
     * @return the address of the page, or empty if the manual is missing
     */
    static Optional<URI> find() {
        return find(System.getProperty(FOLDER_PROPERTY), codeLocation());
    }

    /**
     * Finds the first page of the manual.
     *
     * @param folder the folder of the manual, or {@code null} to look next to the jar
     * @param jar the jar of the client, or {@code null} if it does not run from a file
     * @return the address of the page, or empty if the manual is missing
     */
    static Optional<URI> find(String folder, Path jar) {
        Path manual = null;
        if (folder != null) {
            manual = Path.of(folder);
        } else if (jar != null) {
            manual = jar.resolveSibling("manual");
        }
        return Optional.ofNullable(manual).map(path -> path.resolve("index.html").toAbsolutePath())
                .filter(Files::isRegularFile).map(Path::toUri);
    }

    /**
     * Returns where the classes of the client come from.
     *
     * @return the jar or folder, or {@code null} if it is no file, as in the runtime of a native package
     */
    private static Path codeLocation() {
        CodeSource source = Manual.class.getProtectionDomain().getCodeSource();
        if (source == null || source.getLocation() == null || !"file".equals(source.getLocation().getProtocol())) {
            return null;
        }
        try {
            return Path.of(source.getLocation().toURI());
        } catch (URISyntaxException e) {
            throw new IllegalStateException("Invalid location of the client: " + source.getLocation(), e);
        }
    }
}
