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

package freerails.io.scenario;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import freerails.model.economy.Sentiment;
import freerails.model.scenario.ScenarioData;
import freerails.model.simulation.Clock;
import freerails.model.simulation.Time;
import freerails.model.scenario.ScenarioWorldInitializer;
import freerails.model.track.TrackType;
import freerails.model.world.TerrainTile;
import freerails.model.world.World;
import freerails.util.geometry.IntPoint2D;
import freerails.util.TestUtils;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.net.URISyntaxException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.IntStream;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Tests reading and writing scenario files.
 */
public class ScenarioFilesTest {

    /**
     * Tests scenario data round trips and builds equivalent world configuration behavior.
     * @throws Exception if the test scenario data round trips and builds equivalent world configuration operation fails.
     */
    @Test
    public void testScenarioDataRoundTripsAndBuildsEquivalentWorldConfiguration() throws Exception {
        ScenarioData original = new ClasspathScenarioSource().load("Small South America");
        ScenarioData configured = new ScenarioData(
                original.engines(),
                original.cities(),
                original.cargos(),
                original.terrainTypes(),
                original.trackTypes(),
                original.sentiments(),
                original.rules(),
                original.terrainMap(),
                new Clock(1900, 100, new Time(15)),
                4,
                false,
                List.of("Erie Railroad", "Condor Line"));
        Path temporaryDirectory = Files.createTempDirectory("freerails-scenario-test");

        try {
            ScenarioFiles.save(creator(temporaryDirectory), configured);
            ScenarioData loaded = loadFromDirectory(temporaryDirectory);

            assertEquals(configured, loaded);
            assertEquals(configured.rules(), loaded.rules());
            assertFalse(loaded.cityGrowthEnabled());

            World world = loaded.toWorldBuilder().build();
            assertFalse(world.isCityGrowthEnabled());
            var terrainMap = loaded.terrainMap();
            for (int x = 0; x < terrainMap.getWidth(); x++) {
                for (int y = 0; y < terrainMap.getHeight(); y++) {
                    world.setTile(new IntPoint2D(x, y), new TerrainTile(terrainMap.get(x, y)));
                }
            }

            assertEquals(configured, ScenarioData.fromWorld(world));

            Path settingsPath = temporaryDirectory.resolve("scenario_settings.json");
            JsonObject legacySettings = JsonParser.parseString(Files.readString(settingsPath)).getAsJsonObject();
            legacySettings.remove("cityGrowthEnabled");
            Files.writeString(settingsPath, legacySettings.toString());
            ScenarioData loadedLegacySettings =
                    loadFromDirectory(temporaryDirectory);
            assertTrue(loadedLegacySettings.cityGrowthEnabled());
        } finally {
            TestUtils.deleteDirectory(temporaryDirectory);
        }
    }

    /**
     * Tests missing scenario settings default city growth to enabled behavior.
     * @throws Exception if the test missing scenario settings default city growth to enabled operation fails.
     */
    @Test
    public void testMissingScenarioSettingsDefaultCityGrowthToEnabled() throws Exception {
        ScenarioData scenario = new ClasspathScenarioSource().load("Small South America");

        assertTrue(scenario.cityGrowthEnabled());
        assertTrue(scenario.toWorldBuilder().build().isCityGrowthEnabled());
    }

    /**
     * Tests that the classpath scenario source supplies and initializes built-in scenarios.
     * @throws Exception if a built-in scenario cannot be loaded.
     */
    @Test
    public void testClasspathScenarioSourceLoadsAndInitializesScenario() throws Exception {
        ClasspathScenarioSource source = new ClasspathScenarioSource();

        assertEquals("South America", source.names().get(0));
        assertEquals("Small South America", source.names().get(1));

        ScenarioData scenario = source.load("Small South America");
        World world = ScenarioWorldInitializer.createWorld(scenario);

        assertEquals(scenario.terrainMap().getWidth(), world.getMapSize().x());
        assertEquals(scenario.terrainMap().getHeight(), world.getMapSize().y());
    }

    /**
     * Tests that a new game's world gets a player for each name, in order and with the starting
     * finances of a new player, and that names differing only in case are refused.
     * @throws Exception if a built-in scenario cannot be loaded.
     */
    @Test
    public void testCreateWorldAddsThePlayers() throws Exception {
        ScenarioData scenario = new ClasspathScenarioSource().load("Small South America");

        World world = ScenarioWorldInitializer.createWorld(scenario, List.of("Anna", "Bert"));

        assertEquals(2, world.getPlayers().size());
        assertEquals("Anna", world.getPlayer(0).getName());
        assertEquals(1, world.getPlayer(1).getId());
        assertEquals("Bert", world.getPlayer(1).getName());
        assertTrue(world.getRailroadNames().contains(world.getRailroadName(world.getPlayer(0))));
        assertNotEquals(world.getRailroadName(world.getPlayer(0)), world.getRailroadName(world.getPlayer(1)),
                "Each railroad has its own name.");
        assertFalse(world.getTransactions(world.getPlayer(1)).isEmpty(),
                "New players start with their starting transactions.");

        try {
            ScenarioWorldInitializer.createWorld(scenario, List.of("Anna", "ANNA"));
            fail("Names that differ only in case are refused.");
        } catch (IllegalArgumentException expected) {
            // expected
        }
    }

    /**
     * Tests that a game with more players than the scenario has railroad names still gives each
     * railroad its own name.
     * @throws Exception if a built-in scenario cannot be loaded.
     */
    @Test
    public void testMoreRailroadsThanNames() throws Exception {
        ScenarioData scenario = new ClasspathScenarioSource().load("Small South America");
        List<String> players = IntStream.range(0, scenario.railroadNames().size() + 2)
                .mapToObj(i -> "Player " + i).toList();

        World world = ScenarioWorldInitializer.createWorld(scenario, players);

        assertEquals(players.size(), world.getPlayers().stream().map(world::getRailroadName).distinct().count());
    }

    /**
     * Tests that the classpath scenario source also loads scenarios packaged in a JAR, where the
     * resources cannot be read as files.
     * @throws Exception if the JAR cannot be built or the scenario cannot be loaded.
     */
    @Test
    public void testClasspathScenarioSourceLoadsScenarioFromJar() throws Exception {
        Path temporaryDirectory = Files.createTempDirectory("freerails-scenario-jar-test");
        try {
            Path jar = temporaryDirectory.resolve("scenarios.jar");
            try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(jar))) {
                File[] files = scenarioDirectory().listFiles(File::isFile);
                assertNotNull(files);
                for (File file : files) {
                    out.putNextEntry(new JarEntry("freerails/data/scenario/" + file.getName()));
                    Files.copy(file.toPath(), out);
                    out.closeEntry();
                }
            }

            ScenarioData expected = new ClasspathScenarioSource().load("Small South America");
            try (URLClassLoader jarOnly = new URLClassLoader(new URL[]{jar.toUri().toURL()}, null)) {
                ScenarioData loaded = new ClasspathScenarioSource(jarOnly).load("Small South America");
                assertEquals(expected, loaded);
            }
        } finally {
            TestUtils.deleteDirectory(temporaryDirectory);
        }
    }

    /**
     * Tests that a missing required scenario file is reported with its name.
     * @throws Exception if the temporary directory cannot be used.
     */
    @Test
    public void testMissingScenarioFileIsReported() throws Exception {
        Path temporaryDirectory = Files.createTempDirectory("freerails-scenario-missing-test");
        try {
            loadFromDirectory(temporaryDirectory);
            fail("Expected FileNotFoundException");
        } catch (FileNotFoundException expected) {
            assertEquals("Missing scenario file: engines.json", expected.getMessage());
        } finally {
            TestUtils.deleteDirectory(temporaryDirectory);
        }
    }

    /**
     * Tests that a settings file that gives only some settings uses the defaults for the others.
     * @throws Exception if the scenario cannot be written or loaded.
     */
    @Test
    public void testPartialSettingsUseTheDefaults() throws Exception {
        ScenarioData original = new ClasspathScenarioSource().load("Small South America");
        Path temporaryDirectory = Files.createTempDirectory("freerails-scenario-settings-test");
        try {
            ScenarioFiles.save(creator(temporaryDirectory), original);
            Files.writeString(temporaryDirectory.resolve(ScenarioFiles.SETTINGS_FILE), "{\"cityGrowthEnabled\": false}");

            ScenarioData loaded = loadFromDirectory(temporaryDirectory);

            assertFalse(loaded.cityGrowthEnabled());
            assertEquals(ScenarioData.DEFAULT_SENTIMENT_ID, loaded.currentSentimentId());
            assertEquals(ScenarioData.defaultClock(), loaded.clock());
        } finally {
            TestUtils.deleteDirectory(temporaryDirectory);
        }
    }

    /**
     * Tests the JSON members written for terrain and track types: terrain costs use their
     * current names, and track types are written as their definition without derived values.
     * @throws Exception if the scenario cannot be written.
     */
    @Test
    public void testWrittenDefinitionsUseTheCurrentFormat() throws Exception {
        ScenarioData original = new ClasspathScenarioSource().load("Small South America");
        Path temporaryDirectory = Files.createTempDirectory("freerails-scenario-format-test");
        try {
            ScenarioFiles.save(creator(temporaryDirectory), original);

            String terrainJson = Files.readString(temporaryDirectory.resolve(ScenarioFiles.TERRAIN_TYPES_FILE));
            assertTrue(terrainJson.contains("\"trackConstructionCostPerMile\""));
            assertTrue(terrainJson.contains("\"industryBuildCost\""));
            String trackJson = Files.readString(temporaryDirectory.resolve(ScenarioFiles.TRACK_TYPES_FILE));
            assertTrue(trackJson.contains("\"validTrackConfigurations\""));
            assertFalse(trackJson.contains("allValidTrackConfigurations"));
        } finally {
            TestUtils.deleteDirectory(temporaryDirectory);
        }
    }

    /**
     * Tests that invalid definitions are reported as I/O errors that say what is wrong: a track
     * type that fails validation, a track type without its collections, a null element, and
     * two definitions with the same identifier.
     */
    @Test
    public void testInvalidDefinitionsAreReportedAsIOErrors() {
        String singleAndDouble = "[{\"id\": 0, \"name\": \"t\", \"category\": \"TRACK\", "
                + "\"properties\": [\"SINGLE\", \"DOUBLE\"], \"yearlyMaintenance\": 0, "
                + "\"purchasingPrice\": 0, \"fixedCost\": 0, \"validTerrainCategories\": [], "
                + "\"validTrackConfigurations\": []}]";
        String withoutProperties = "[{\"id\": 0, \"name\": \"t\", \"category\": \"TRACK\"}]";

        IOException invalid = TestUtils.assertThrows(IOException.class,
                () -> ScenarioJson.loadSet(stream(singleAndDouble), TrackType.class));
        assertTrue(invalid.getMessage().contains("single and double"), invalid.getMessage());
        IOException missing = TestUtils.assertThrows(IOException.class,
                () -> ScenarioJson.loadSet(stream(withoutProperties), TrackType.class));
        assertTrue(missing.getMessage().contains("properties"), missing.getMessage());
        TestUtils.assertThrows(IOException.class, () -> ScenarioJson.loadSet(stream("[null]"), TrackType.class));
        TestUtils.assertThrows(IOException.class, () -> ScenarioJson.loadSet(stream("null"), Sentiment.class));
        TestUtils.assertThrows(IOException.class, () -> ScenarioJson.loadSet(stream("{"), Sentiment.class));
        TestUtils.assertThrows(IOException.class, () -> ScenarioJson.loadSet(
                stream("[{\"id\": 1}, {\"id\": 1}]"), Sentiment.class));
    }

    /**
     * Tests that an invalid scenario file is reported with its name.
     * @throws Exception if the scenario cannot be written.
     */
    @Test
    public void testInvalidScenarioFileIsReportedWithItsName() throws Exception {
        ScenarioData original = new ClasspathScenarioSource().load("Small South America");
        Path temporaryDirectory = Files.createTempDirectory("freerails-scenario-invalid-test");
        try {
            ScenarioFiles.save(creator(temporaryDirectory), original);
            Files.writeString(temporaryDirectory.resolve(ScenarioFiles.RULES_FILE), "{ not json");

            IOException e = TestUtils.assertThrows(IOException.class,
                    () -> loadFromDirectory(temporaryDirectory));
            assertTrue(e.getMessage().contains(ScenarioFiles.RULES_FILE), e.getMessage());
        } finally {
            TestUtils.deleteDirectory(temporaryDirectory);
        }
    }

    /**
     * Tests that an unknown scenario name is refused before any file is read.
     */
    @Test
    public void testUnknownScenarioIsRefused() {
        IOException e = TestUtils.assertThrows(IOException.class,
                () -> new ClasspathScenarioSource().load("Atlantis"));
        assertEquals("Unknown scenario: Atlantis", e.getMessage());
    }

    /**
     * Loads a scenario from the files in a directory.
     *
     * @param directory scenario data directory
     * @return the loaded scenario
     * @throws IOException if a file is missing, cannot be read or is invalid
     */
    private static ScenarioData loadFromDirectory(Path directory) throws IOException {
        return ScenarioFiles.load(name -> {
            Path file = directory.resolve(name);
            return Files.isRegularFile(file) ? Files.newInputStream(file) : null;
        });
    }

    /**
     * Creates scenario files in a directory.
     *
     * @param directory scenario data directory
     * @return creates the files
     */
    private static ScenarioFiles.ScenarioFileCreator creator(Path directory) {
        return name -> Files.newOutputStream(directory.resolve(name));
    }

    /**
     * Returns a stream over a JSON text.
     *
     * @param json the JSON text
     * @return the stream
     */
    private static InputStream stream(String json) {
        return new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Performs scenario directory.
     * @return the result of scenario directory.
     * @throws URISyntaxException if the scenario directory operation fails.
     */
    private static File scenarioDirectory() throws URISyntaxException {
        return new File(ScenarioFilesTest.class
                .getResource("/freerails/data/scenario/")
                .toURI());
    }
}
