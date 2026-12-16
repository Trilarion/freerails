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

package freerails.io.savegame;

import freerails.server.storage.SavedGame;
import freerails.server.storage.SavedGameStore;
import freerails.util.io.FileUtils;
import freerails.util.serialization.SerializationFilter;
import org.tinylog.Logger;
import org.tinylog.TaggedLogger;

import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.ObjectStreamException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import java.util.zip.ZipException;

/**
 * Loads and saves games (world and player accounts) as files in the configured save-game
 * directory. A saved game's name is its file name without the {@link #FILE_SUFFIX}; callers
 * never see the suffix.
 *
 * <p>A save-game file is a gzipped Java object stream containing, in order: the {@link #MAGIC}
 * number, the {@link #FORMAT_VERSION}, the build version that wrote the file (informational only),
 * and the {@link SavedGame}.
 */
public final class FileSavedGameStore implements SavedGameStore {

    /** Identifies FreeRails save-game files ("FRSV"). */
    static final int MAGIC = 0x46525356;
    /**
     * Version of the save-game structure. Bump it whenever {@code SaveGameFormatTest} reports that
     * the structure of the serialized classes changed, then regenerate the test's golden file.
     */
    static final int FORMAT_VERSION = 12;
    /** Suffix of save-game files; it is not part of a saved game's name. */
    static final String FILE_SUFFIX = ".sav";
    /** Deserialization limits and class allowlist for save-game files. */
    private static final SerializationFilter INPUT_FILTER =
            new SerializationFilter(1_000, 50_000_000, 1024L * 1024 * 1024, 50_000_000, List.of("freerails."));
    private static final TaggedLogger logger = Logger.tag("FileSavedGameStore");
    private final Path saveGameDirectory;
    private final String buildVersion;

    /**
     * Creates a store for the specified save-game directory.
     *
     * @param saveGameDirectory directory used for save-game files
     * @param buildVersion description of this build, written into save games for information
     */
    public FileSavedGameStore(Path saveGameDirectory, String buildVersion) {
        this.saveGameDirectory = Objects.requireNonNull(saveGameDirectory, "saveGameDirectory");
        this.buildVersion = Objects.requireNonNull(buildVersion, "buildVersion");
    }

    /**
     * Returns the names of the save-game files in the configured directory, without their
     * suffix and in alphabetical order.
     *
     * @return the available save-game names
     */
    @Override
    public List<String> names() {
        if (!Files.isDirectory(saveGameDirectory)) {
            return List.of();
        }
        try (Stream<Path> files = Files.list(saveGameDirectory)) {
            return files.filter(Files::isRegularFile)
                    .map(file -> file.getFileName().toString())
                    .filter(fileName -> fileName.endsWith(FILE_SUFFIX) && fileName.length() > FILE_SUFFIX.length())
                    .map(fileName -> fileName.substring(0, fileName.length() - FILE_SUFFIX.length()))
                    .sorted()
                    .toList();
        } catch (IOException e) {
            throw new IllegalStateException("Could not list save games in " + saveGameDirectory, e);
        }
    }

    /**
     * Serializes a saved game to a compressed save-game file. The file is written to a temporary
     * file first and then moved into place, so an existing save game is never left half-written.
     *
     * @param name the saved game's name
     * @param savedGame the world and player accounts to save
     * @throws IOException if the operation cannot complete because of an input/output error
     */
    @Override
    public void save(String name, SavedGame savedGame) throws IOException {
        long startTime = System.currentTimeMillis();
        logger.info("Saving game..  " + name);

        Path saveGameFile = saveGameFile(name);
        Files.createDirectories(saveGameDirectory);
        Path temporaryFile = Files.createTempFile(saveGameDirectory, name, ".tmp");
        try {
            try (OutputStream fileOutputStream = Files.newOutputStream(temporaryFile);
                 ObjectOutputStream objectOutputStream = new ObjectOutputStream(
                         new GZIPOutputStream(fileOutputStream))) {
                objectOutputStream.writeInt(MAGIC);
                objectOutputStream.writeInt(FORMAT_VERSION);
                objectOutputStream.writeUTF(buildVersion);
                objectOutputStream.writeObject(savedGame);
            }
            FileUtils.moveReplacing(temporaryFile, saveGameFile);
        } finally {
            Files.deleteIfExists(temporaryFile);
        }

        long finishTime = System.currentTimeMillis();
        logger.info("done, " + (finishTime - startTime));
    }

    /**
     * Loads and decompresses a saved game from a save-game file.
     *
     * @param name the saved game's name
     * @return the loaded world and player accounts
     * @throws IOException if the file is not a readable save game of the current format
     */
    @Override
    public SavedGame load(String name) throws IOException {
        long startTime = System.currentTimeMillis();
        logger.info("Loading game..  " + name);

        try (InputStream fileInputStream = Files.newInputStream(saveGameFile(name));
             ObjectInputStream objectInputStream = new ObjectInputStream(new GZIPInputStream(fileInputStream))) {
            objectInputStream.setObjectInputFilter(INPUT_FILTER);

            if (objectInputStream.readInt() != MAGIC) {
                // What follows another magic number is unknown, so the writing build cannot be read.
                throw new IOException(name + " is not a FreeRails save game (written by an unknown build), "
                        + "so this build (" + buildVersion + ") cannot load it");
            }
            int formatVersion = objectInputStream.readInt();
            String writtenBy = objectInputStream.readUTF();
            if (formatVersion != FORMAT_VERSION) {
                throw new IOException("Save game " + name + " has format " + formatVersion
                        + " (written by build " + writtenBy + "), but this build ("
                        + buildVersion + ") only supports format " + FORMAT_VERSION);
            }

            if (!(objectInputStream.readObject() instanceof SavedGame savedGame)) {
                throw new IOException("Save game does not contain a saved game: " + name);
            }

            long finishTime = System.currentTimeMillis();
            logger.info("done, written by build " + writtenBy + ", " + (finishTime - startTime));

            return savedGame;
        } catch (ClassNotFoundException | ObjectStreamException | EOFException | ZipException e) {
            throw new IOException("Could not read save game " + name + ": " + e.getMessage(), e);
        }
    }

    /**
     * Resolves the file of a saved game inside the configured directory.
     *
     * @param name the saved game's name
     * @return the save-game file
     * @throws IOException if the name is not usable as a file name
     */
    private Path saveGameFile(String name) throws IOException {
        try {
            Path fileName = Path.of(name);
            if (name.isEmpty() || fileName.isAbsolute() || fileName.getNameCount() != 1
                    || ".".equals(name) || "..".equals(name)) {
                throw new IOException("Save-game name must be a plain name: " + name);
            }
            return saveGameDirectory.resolve(name + FILE_SUFFIX);
        } catch (InvalidPathException e) {
            throw new IOException("Invalid save-game name: " + name, e);
        }
    }
}
