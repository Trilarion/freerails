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

package freerails.util.io;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * General-purpose file helpers.
 */
public final class FileUtils {

    /**
     * Prevents instantiation of this utility class.
     */
    private FileUtils() {
    }

    /**
     * Writes the content of a file.
     */
    @FunctionalInterface
    public interface Writer {

        /**
         * Writes the content.
         *
         * @param file the file to write to, which exists and is empty
         * @throws IOException if the file cannot be written
         */
        void write(Path file) throws IOException;
    }

    /**
     * Writes a file under a temporary name in the same folder and then moves it over the target, so that
     * a failed write keeps the old file. Creates missing parent folders. Where the file system has
     * such permissions, only the owner can read the new file.
     *
     * @param target file to create or replace
     * @param writer writes the content
     * @throws IOException if the file cannot be written or moved
     */
    public static void writeReplacing(Path target, Writer writer) throws IOException {
        Path absolute = target.toAbsolutePath();
        Path folder = absolute.getParent();
        Files.createDirectories(folder);
        Path temporary = Files.createTempFile(folder, absolute.getFileName().toString(), ".tmp");
        try {
            writer.write(temporary);
            moveReplacing(temporary, absolute);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    /**
     * Moves a file over a target file, atomically if the file system supports it and
     * otherwise as a plain replacing move.
     *
     * @param source file to move
     * @param target file to replace
     * @throws IOException if the file cannot be moved
     */
    public static void moveReplacing(Path source, Path target) throws IOException {
        try {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
