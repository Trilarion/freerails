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

import freerails.model.world.World;
import freerails.server.storage.PlayerAccount;
import freerails.server.storage.SavedGame;
import freerails.util.geometry.IntPoint2D;
import freerails.util.TestUtils;
import freerails.model.WorldGenerator;
import junit.framework.TestCase;

import java.io.File;
import java.io.IOException;
import java.io.InvalidClassException;
import java.io.NotSerializableException;
import java.io.ObjectOutputStream;
import java.io.Serial;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import java.util.zip.GZIPOutputStream;

/** Tests save-game file location and persistence behavior. */
public class FileSavedGameStoreTest extends TestCase {

    /**
     * Tests saving, listing, and loading games from the configured directory.
     *
     * @throws Exception if the save-game round trip fails
     */
    public void testSaveListAndLoadUseConfiguredDirectory() throws Exception {
        Path parentDirectory = Files.createTempDirectory("freerails-savegame-test");
        Path saveGameDirectory = parentDirectory.resolve("FreeRails User Data");
        FileSavedGameStore store = new FileSavedGameStore(saveGameDirectory, "test build");
        String saveGameName = "round-trip";

        try {
            SavedGame savedGame = createSavedGame();
            store.save(saveGameName, savedGame);

            assertTrue(Files.isDirectory(saveGameDirectory));
            assertTrue(Files.isRegularFile(saveGameDirectory.resolve("round-trip.sav")));
            assertEquals(List.of(saveGameName), store.names());

            SavedGame loadedGame = store.load(saveGameName);
            assertEquals(savedGame.accounts(), loadedGame.accounts());
            assertEquals(WorldGenerator.TEST_PLAYER.getName(), loadedGame.world().getPlayer(0).getName());
        } finally {
            TestUtils.deleteDirectory(parentDirectory);
        }
    }

    /**
     * Tests that save-game filenames cannot resolve outside their configured directory.
     *
     * @throws Exception if the invalid save-game path is accepted
     */
    public void testRejectsSaveGamePaths() throws Exception {
        Path parentDirectory = Files.createTempDirectory("freerails-savegame-path-test");
        Path saveGameDirectory = parentDirectory.resolve("FreeRails User Data");
        FileSavedGameStore store = new FileSavedGameStore(saveGameDirectory, "test build");

        try {
            TestUtils.assertThrows(IOException.class, () -> store.save(
                    "../outside", createSavedGame()));
            assertFalse(Files.exists(parentDirectory.resolve("outside.sav")));
            assertFalse(Files.exists(saveGameDirectory));
        } finally {
            TestUtils.deleteDirectory(parentDirectory);
        }
    }

    /**
     * Tests that saving replaces an existing save game and leaves no temporary files.
     *
     * @throws Exception if the save-game round trip fails
     */
    public void testSaveOverwritesExistingSaveGame() throws Exception {
        Path saveGameDirectory = Files.createTempDirectory("freerails-savegame-overwrite-test");
        FileSavedGameStore store = new FileSavedGameStore(saveGameDirectory, "test build");

        try {
            store.save("game", createSavedGame());
            store.save("game", createSavedGame());

            assertNotNull(store.load("game"));
            assertEquals(List.of("game.sav"), listFileNames(saveGameDirectory));
        } finally {
            TestUtils.deleteDirectory(saveGameDirectory);
        }
    }

    /**
     * Tests that a save that fails while writing keeps the previous save game intact.
     *
     * @throws Exception if the previous save game was damaged
     */
    public void testFailedSaveKeepsPreviousSaveGame() throws Exception {
        Path saveGameDirectory = Files.createTempDirectory("freerails-savegame-failure-test");
        FileSavedGameStore store = new FileSavedGameStore(saveGameDirectory, "test build");

        try {
            store.save("game", createSavedGame());
            byte[] previous = Files.readAllBytes(saveGameDirectory.resolve("game.sav"));

            World failingWorld = new UnserializableWorld();
            failingWorld.addPlayer(WorldGenerator.TEST_PLAYER);
            SavedGame failingGame = new SavedGame(failingWorld, List.of(account()));
            TestUtils.assertThrows(NotSerializableException.class,
                    () -> store.save("game", failingGame));

            assertTrue(Arrays.equals(previous, Files.readAllBytes(saveGameDirectory.resolve("game.sav"))));
            assertEquals(List.of("game.sav"), listFileNames(saveGameDirectory));
        } finally {
            TestUtils.deleteDirectory(saveGameDirectory);
        }
    }

    /**
     * Tests that files without a matching header are rejected with an {@link IOException}.
     *
     * @throws Exception if an invalid file is accepted
     */
    public void testRejectsInvalidSaveGameFiles() throws Exception {
        Path saveGameDirectory = Files.createTempDirectory("freerails-savegame-invalid-test");
        FileSavedGameStore store = new FileSavedGameStore(saveGameDirectory, "test build");

        try {
            Files.writeString(saveGameDirectory.resolve("plain.sav"), "not a save game");
            writeGzippedObjectStream(saveGameDirectory.resolve("magic.sav"), out -> {
                out.writeInt(0x12345678);
                out.writeInt(FileSavedGameStore.FORMAT_VERSION);
                out.writeUTF("test");
            });
            writeGzippedObjectStream(saveGameDirectory.resolve("format.sav"), out -> {
                out.writeInt(FileSavedGameStore.MAGIC);
                out.writeInt(FileSavedGameStore.FORMAT_VERSION + 1);
                out.writeUTF("test");
            });
            writeGzippedObjectStream(saveGameDirectory.resolve("truncated.sav"), out ->
                    out.writeInt(FileSavedGameStore.MAGIC));
            writeGzippedObjectStream(saveGameDirectory.resolve("legacy.sav"), out -> {
                out.writeObject("1");
                out.writeObject(createSavedGame());
            });
            writeGzippedObjectStream(saveGameDirectory.resolve("payload.sav"), out -> {
                out.writeInt(FileSavedGameStore.MAGIC);
                out.writeInt(FileSavedGameStore.FORMAT_VERSION);
                out.writeUTF("test");
                out.writeObject("not a saved game");
            });

            for (String name : List.of("plain", "magic", "format", "truncated",
                    "legacy", "payload")) {
                TestUtils.assertThrows(IOException.class, () -> store.load(name));
            }

            String otherMagic = TestUtils.assertThrows(IOException.class, () -> store.load("magic")).getMessage();
            assertTrue(otherMagic, otherMagic.contains("unknown build") && otherMagic.contains("test build"));
            String otherFormat = TestUtils.assertThrows(IOException.class, () -> store.load("format")).getMessage();
            assertTrue(otherFormat, otherFormat.contains("written by build test)") && otherFormat.contains("test build"));
        } finally {
            TestUtils.deleteDirectory(saveGameDirectory);
        }
    }

    /**
     * Tests that save games containing classes outside the allowlist are rejected.
     *
     * @throws Exception if the disallowed class is deserialized
     */
    public void testRejectsDisallowedClasses() throws Exception {
        Path saveGameDirectory = Files.createTempDirectory("freerails-savegame-filter-test");
        FileSavedGameStore store = new FileSavedGameStore(saveGameDirectory, "test build");

        try {
            writeGzippedObjectStream(saveGameDirectory.resolve("evil.sav"), out -> {
                out.writeInt(FileSavedGameStore.MAGIC);
                out.writeInt(FileSavedGameStore.FORMAT_VERSION);
                out.writeUTF("test");
                out.writeObject(new File("evil"));
            });

            IOException e = TestUtils.assertThrows(IOException.class, () -> store.load("evil"));
            assertTrue(e.getCause() instanceof InvalidClassException);
        } finally {
            TestUtils.deleteDirectory(saveGameDirectory);
        }
    }

    /**
     * Tests that the listed names are the save-game file names without their suffix, sorted,
     * and that other files and directories are ignored.
     *
     * @throws Exception if the directory cannot be prepared
     */
    public void testNamesStripTheSuffixAndIgnoreOtherFiles() throws Exception {
        Path saveGameDirectory = Files.createTempDirectory("freerails-savegame-names-test");
        FileSavedGameStore store = new FileSavedGameStore(saveGameDirectory, "test build");

        try {
            Files.writeString(saveGameDirectory.resolve("b.sav"), "");
            Files.writeString(saveGameDirectory.resolve("a.sav"), "");
            Files.writeString(saveGameDirectory.resolve("settings.json"), "");
            Files.writeString(saveGameDirectory.resolve(".sav"), "");
            Files.createDirectory(saveGameDirectory.resolve("folder.sav"));

            assertEquals(List.of("a", "b"), store.names());
        } finally {
            TestUtils.deleteDirectory(saveGameDirectory);
        }
    }

    /**
     * Tests that a missing save-game directory lists no saved games.
     */
    public void testNamesOfMissingDirectoryIsEmpty() {
        FileSavedGameStore store = new FileSavedGameStore(Path.of("does-not-exist-freerails"), "test build");

        assertEquals(List.of(), store.names());
    }

    private static List<String> listFileNames(Path directory) throws IOException {
        try (Stream<Path> files = Files.list(directory)) {
            return files.map(file -> file.getFileName().toString()).sorted().toList();
        }
    }

    private static void writeGzippedObjectStream(Path file, ObjectStreamWriter writer) throws IOException {
        try (ObjectOutputStream out = new ObjectOutputStream(new GZIPOutputStream(Files.newOutputStream(file)))) {
            writer.write(out);
        }
    }

    private static PlayerAccount account() {
        return new PlayerAccount(WorldGenerator.TEST_PLAYER.getName(), "secret");
    }

    private static SavedGame createSavedGame() {
        World world = WorldGenerator.defaultWorld();
        world.addPlayer(WorldGenerator.TEST_PLAYER);
        return new SavedGame(world, List.of(account()));
    }

    /** Writes the contents of a test save-game file. */
    @FunctionalInterface
    private interface ObjectStreamWriter {
        void write(ObjectOutputStream out) throws IOException;
    }

    /** World whose serialization fails after part of the stream has been written. */
    private static final class UnserializableWorld extends World {

        @Serial
        private static final long serialVersionUID = 1L;
        @SuppressWarnings({"unused", "serial"})
        private final Object unserializable = new Object();

        UnserializableWorld() {
            super(WorldGenerator.minimalWorldBuilder(new IntPoint2D(20, 20)));
        }
    }
}
