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
import freerails.model.WorldGenerator;
import freerails.model.scenario.ScenarioData;
import freerails.model.world.TerrainTile;
import freerails.model.world.World;
import freerails.server.storage.GameData;
import freerails.server.storage.GameEntry;
import freerails.server.storage.PlayerAccount;
import freerails.util.TestUtils;
import freerails.util.geometry.IntPoint2D;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests the names, the places, and the checks of game files. */
public class FileGameStoreTest {

    private static final List<GameEntry> BUNDLED = Stream.concat(new ClasspathScenarioSource().names().stream(),
                    TestScenario.isIncluded() ? Stream.of(TestScenario.NAME) : Stream.empty())
            .map(name -> new GameEntry(name, false)).toList();

    private Path parent;
    private Path folder;
    private FileGameStore store;

    /** Creates a store in a folder that does not exist yet. */
    @BeforeEach
    protected void setUp() throws Exception {
        parent = Files.createTempDirectory("freerails-game-store-test");
        folder = parent.resolve("FreeRails User Data");
        store = new FileGameStore(folder, "test build");
    }

    /** Deletes the folder. */
    @AfterEach
    protected void tearDown() throws Exception {
        TestUtils.deleteDirectory(parent);
    }

    /** Tests saving, listing, and loading a saved game. */
    @Test
    public void testSavesListsAndLoads() throws Exception {
        assertEquals(BUNDLED, store.list(), "Without a folder there are the bundled scenarios.");
        GameData game = createGame();

        store.save("round-trip", game);

        assertEquals(List.of("round-trip.freerails.zip"), fileNames());
        assertEquals(new GameEntry("round-trip", true), store.list().getLast());
        assertEquals(BUNDLED.size() + 1, store.list().size());
        GameData loaded = store.load("round-trip");
        assertEquals(game.accounts(), loaded.accounts());
        assertEquals(game.world(), loaded.world());
        assertEquals(game.scenario(), loaded.scenario());
    }

    /** Tests that a game file without game state is a scenario. */
    @Test
    public void testGameFileWithoutStateIsAScenario() throws Exception {
        ScenarioData scenario = store.load("Small South America").scenario();

        store.save("My scenario", GameData.ofScenario(scenario));

        assertEquals(new GameEntry("My scenario", false), store.list().getLast());
        GameData loaded = store.load("My scenario");
        assertFalse(loaded.hasState());
        assertEquals(scenario, loaded.scenario());
    }

    /** Tests that the bundled scenarios cannot be replaced. */
    @Test
    public void testBundledScenariosAreReadOnly() {
        TestUtils.assertThrows(IOException.class, () -> store.save("South America", createGame()));
        TestUtils.assertThrows(IOException.class, () -> store.save("south america", createGame()));
        assertFalse(Files.exists(folder));
    }

    /** Tests that names cannot lead outside the folder. */
    @Test
    public void testRejectsPaths() {
        TestUtils.assertThrows(IOException.class, () -> store.save("../outside", createGame()));
        TestUtils.assertThrows(IOException.class, () -> store.load("../outside"));
        assertFalse(Files.exists(folder));
    }

    /** Tests that saving replaces a game and leaves no temporary files. */
    @Test
    public void testSaveReplacesAGame() throws Exception {
        store.save("game", createGame());
        store.save("game", createGame());

        assertTrue(store.load("game").hasState());
        assertEquals(List.of("game.freerails.zip"), fileNames());
    }

    /** Tests that a save that fails while writing keeps the previous game intact. */
    @Test
    public void testFailedSaveKeepsThePreviousGame() throws Exception {
        store.save("game", createGame());
        byte[] previous = Files.readAllBytes(folder.resolve("game.freerails.zip"));
        GameData failing = GameData.ofGame(new UnreadableWorld(), List.of());
        ((UnreadableWorld) failing.world()).broken = true;

        TestUtils.assertThrows(IllegalStateException.class, () -> store.save("game", failing));

        assertArrayEquals(previous, Files.readAllBytes(folder.resolve("game.freerails.zip")));
        assertEquals(List.of("game.freerails.zip"), fileNames());
    }

    /** Tests that files that are not game files of this format are refused with a reason. */
    @Test
    public void testRejectsInvalidFiles() throws Exception {
        Files.createDirectories(folder);
        Files.writeString(folder.resolve("plain.freerails.zip"), "not a zip file");
        writeZip("empty", Map.of("other.txt", ""));
        writeZip("nothing", Map.of("game.json", ""));
        writeZip("text", Map.of("game.json", "not json"));
        writeZip("incomplete", Map.of("game.json", "{\"formatVersion\": " + GameArchive.FORMAT_VERSION + "}"));
        writeZip("format", Map.of("game.json", "{\"formatVersion\": " + (GameArchive.FORMAT_VERSION + 1)
                + ", \"build\": \"other build\", \"speed\": \"LUDICROUS\"}"));

        for (String name : List.of("plain", "empty", "nothing", "text", "incomplete", "missing")) {
            TestUtils.assertThrows(IOException.class, () -> store.load(name));
        }
        String message = TestUtils.assertThrows(IOException.class, () -> store.load("format")).getMessage();
        assertTrue(message.contains("written by build other build") && message.contains("test build"), message);
        assertTrue(store.list().contains(new GameEntry("plain", true)),
                "An unreadable file is listed, so that the user learns why it does not load.");
    }

    /** Tests that a saved game whose files do not fit together is refused. */
    @Test
    public void testRejectsInvalidState() throws Exception {
        store.save("game", createGame());
        for (Map.Entry<String, String> change : Map.of(
                "tiles.json", "{\"variants\": [[0]], \"track\": []}",
                "players.json", "[{\"id\": 5, \"name\": \"Nobody\"}]",
                "player_0.json", "{}").entrySet()) {
            Path file = folder.resolve("changed.freerails.zip");
            Files.copy(folder.resolve("game.freerails.zip"), file);
            try (var zip = java.nio.file.FileSystems.newFileSystem(file)) {
                Files.writeString(zip.getPath(change.getKey()), change.getValue());
            }
            TestUtils.assertThrows(IOException.class, () -> store.load("changed"));
            Files.delete(file);
        }
    }

    /** Tests that the names are listed without suffix, sorted, and without other files. */
    @Test
    public void testListsOnlyGameFiles() throws Exception {
        Files.createDirectories(folder);
        for (String name : List.of("b.freerails.zip", "a.freerails.zip", "settings.json", ".freerails.zip", "old.sav",
                "other.zip")) {
            Files.writeString(folder.resolve(name), "");
        }
        Files.createDirectory(folder.resolve("folder.freerails.zip"));

        assertEquals(List.of("a", "b"),
                store.list().stream().map(GameEntry::name).skip(BUNDLED.size()).toList());
    }

    private List<String> fileNames() throws IOException {
        try (Stream<Path> files = Files.list(folder)) {
            return files.map(file -> file.getFileName().toString()).sorted().toList();
        }
    }

    private void writeZip(String name, Map<String, String> files) throws IOException {
        try (OutputStream out = Files.newOutputStream(folder.resolve(name + ".freerails.zip"));
             ZipOutputStream zip = new ZipOutputStream(out)) {
            for (Map.Entry<String, String> file : files.entrySet()) {
                zip.putNextEntry(new ZipEntry(file.getKey()));
                zip.write(file.getValue().getBytes(StandardCharsets.UTF_8));
                zip.closeEntry();
            }
        }
    }

    private static GameData createGame() {
        World world = WorldGenerator.defaultWorld();
        world.addPlayer(WorldGenerator.TEST_PLAYER);
        return GameData.ofGame(world, List.of(new PlayerAccount(WorldGenerator.TEST_PLAYER.getName(), "secret")));
    }

    /** World that cannot be read once it is broken, so that writing fails after some files. */
    private static final class UnreadableWorld extends World {

        @java.io.Serial
        private static final long serialVersionUID = 1L;
        private boolean broken;

        private UnreadableWorld() {
            super(WorldGenerator.minimalWorldBuilder(new IntPoint2D(20, 20)));
        }

        @Override
        public TerrainTile getTile(IntPoint2D location) {
            if (broken) {
                throw new IllegalStateException("broken");
            }
            return super.getTile(location);
        }
    }
}
