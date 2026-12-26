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

package freerails.io.game;

import freerails.io.scenario.ClasspathScenarioSource;
import freerails.server.storage.GameData;
import freerails.server.storage.GameEntry;
import freerails.server.storage.GameStore;
import freerails.util.io.FileUtils;
import org.tinylog.Logger;
import org.tinylog.TaggedLogger;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * Supplies the server with the bundled scenarios, which cannot be replaced, and with the game files
 * ({@code GameArchive}) of a folder, which are saved games or further scenarios.
 */
public final class FileGameStore implements GameStore {

    /** Suffix of game files; it is not part of a game's name. */
    static final String FILE_SUFFIX = ".freerails.zip";
    private static final TaggedLogger logger = Logger.tag("FileGameStore");

    private final ClasspathScenarioSource bundled = new ClasspathScenarioSource();
    private final Path folder;
    private final String buildVersion;

    /**
     * Creates a store for the specified folder.
     *
     * @param folder folder of the game files, created when a game is saved
     * @param buildVersion description of this build, written into game files for information
     */
    public FileGameStore(Path folder, String buildVersion) {
        this.folder = Objects.requireNonNull(folder, "folder");
        this.buildVersion = Objects.requireNonNull(buildVersion, "buildVersion");
    }

    /**
     * Returns the bundled scenarios and then the games of the folder in alphabetical order. A file
     * that cannot be read is listed as a saved game, so that loading it tells the user why.
     *
     * @return the entries
     */
    @Override
    public List<GameEntry> list() {
        List<GameEntry> entries = new ArrayList<>();
        bundledNames().forEach(name -> entries.add(new GameEntry(name, false)));
        if (!Files.isDirectory(folder)) {
            return entries;
        }
        try (Stream<Path> files = Files.list(folder)) {
            files.filter(Files::isRegularFile)
                    .map(file -> file.getFileName().toString())
                    .filter(fileName -> fileName.endsWith(FILE_SUFFIX) && fileName.length() > FILE_SUFFIX.length())
                    .map(fileName -> fileName.substring(0, fileName.length() - FILE_SUFFIX.length()))
                    .filter(name -> !isBundled(name))
                    .sorted()
                    .forEach(name -> entries.add(new GameEntry(name, isSavedGame(name))));
        } catch (IOException e) {
            throw new IllegalStateException("Could not list the games in " + folder, e);
        }
        return entries;
    }

    /**
     * Returns the names of the bundled scenarios, with the {@link TestScenario} last if this build has it.
     *
     * @return the names
     */
    private List<String> bundledNames() {
        List<String> names = new ArrayList<>(bundled.names());
        if (TestScenario.isIncluded()) {
            names.add(TestScenario.NAME);
        }
        return names;
    }

    private boolean isSavedGame(String name) {
        try {
            return GameArchive.hasState(folder.resolve(name + FILE_SUFFIX));
        } catch (IOException e) {
            logger.warn("Could not look into the game file {}: {}", name, e.getMessage());
            return true;
        }
    }

    /**
     * Writes a game to a game file. The file is written to a temporary file first and then moved
     * into place, so an existing game is never left half-written.
     *
     * @param name the name of the game
     * @param game the game to save
     * @throws IOException if the game cannot be written or its name cannot be used
     */
    @Override
    public void save(String name, GameData game) throws IOException {
        long startTime = System.currentTimeMillis();
        if (isBundled(name)) {
            throw new IOException("There is a scenario of this name, so choose another one");
        }
        Path file = gameFile(name);
        Files.createDirectories(folder);
        Path temporaryFile = Files.createTempFile(folder, name, ".tmp");
        try {
            try (OutputStream out = Files.newOutputStream(temporaryFile)) {
                GameArchive.write(out, game, buildVersion);
            }
            FileUtils.moveReplacing(temporaryFile, file);
        } finally {
            Files.deleteIfExists(temporaryFile);
        }
        logger.info("Saved game {} in {} ms", name, System.currentTimeMillis() - startTime);
    }

    /**
     * Loads a bundled scenario or a game file.
     *
     * @param name the name of the game
     * @return the game
     * @throws IOException if there is no such game or it cannot be read
     */
    @Override
    public GameData load(String name) throws IOException {
        if (bundled.names().contains(name)) {
            return GameData.ofScenario(bundled.load(name));
        }
        if (TestScenario.isIncluded() && name.equals(TestScenario.NAME)) {
            return TestScenario.load(buildVersion);
        }
        long startTime = System.currentTimeMillis();
        Path file = gameFile(name);
        try {
            GameData game = GameArchive.read(file, buildVersion);
            logger.info("Loaded game {} in {} ms", name, System.currentTimeMillis() - startTime);
            return game;
        } catch (NoSuchFileException e) {
            throw new IOException("There is no game " + name, e);
        } catch (IOException e) {
            throw new IOException("Could not read the game file " + name + ": " + e.getMessage(), e);
        }
    }

    private boolean isBundled(String name) {
        return bundledNames().stream().anyMatch(name::equalsIgnoreCase);
    }

    /**
     * Resolves the file of a game inside the folder.
     *
     * @param name the name of the game
     * @return the game file
     * @throws IOException if the name is not usable as a file name
     */
    private Path gameFile(String name) throws IOException {
        try {
            Path fileName = Path.of(name);
            if (name.isEmpty() || fileName.isAbsolute() || fileName.getNameCount() != 1
                    || ".".equals(name) || "..".equals(name)) {
                throw new IOException("The name of a game must be a plain name: " + name);
            }
            return folder.resolve(name + FILE_SUFFIX);
        } catch (InvalidPathException e) {
            throw new IOException("Invalid name of a game: " + name, e);
        }
    }
}
