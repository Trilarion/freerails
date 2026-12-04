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
import freerails.model.scenario.ScenarioData;
import freerails.model.simulation.Clock;
import freerails.model.simulation.Time;
import freerails.model.scenario.ScenarioWorldInitializer;
import freerails.model.world.TerrainTile;
import freerails.model.world.World;
import freerails.util.geometry.IntPoint2D;
import freerails.util.TestUtils;
import junit.framework.TestCase;

import java.io.File;
import java.io.FileNotFoundException;
import java.net.URISyntaxException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

/**
 * Tests scenario data loader behavior.
 */
public class ScenarioDataLoaderTest extends TestCase {

    /**
     * Tests scenario data round trips and builds equivalent world configuration behavior.
     * @throws Exception if the test scenario data round trips and builds equivalent world configuration operation fails.
     */
    public void testScenarioDataRoundTripsAndBuildsEquivalentWorldConfiguration() throws Exception {
        ScenarioData original = ScenarioDataLoader.load(scenarioDirectory(), "small_south_america");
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
                false);
        Path temporaryDirectory = Files.createTempDirectory("freerails-scenario-test");

        try {
            ScenarioDataLoader.save(temporaryDirectory.toFile(), "small_south_america", configured);
            ScenarioData loaded = ScenarioDataLoader.load(temporaryDirectory.toFile(), "small_south_america");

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
                    ScenarioDataLoader.load(temporaryDirectory.toFile(), "small_south_america");
            assertTrue(loadedLegacySettings.cityGrowthEnabled());
        } finally {
            TestUtils.deleteDirectory(temporaryDirectory);
        }
    }

    /**
     * Tests missing scenario settings default city growth to enabled behavior.
     * @throws Exception if the test missing scenario settings default city growth to enabled operation fails.
     */
    public void testMissingScenarioSettingsDefaultCityGrowthToEnabled() throws Exception {
        ScenarioData scenario = ScenarioDataLoader.load(scenarioDirectory(), "small_south_america");

        assertTrue(scenario.cityGrowthEnabled());
        assertTrue(scenario.toWorldBuilder().build().isCityGrowthEnabled());
    }

    /**
     * Tests that the classpath scenario source supplies and initializes built-in scenarios.
     * @throws Exception if a built-in scenario cannot be loaded.
     */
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
    public void testCreateWorldAddsThePlayers() throws Exception {
        ScenarioData scenario = new ClasspathScenarioSource().load("Small South America");

        World world = ScenarioWorldInitializer.createWorld(scenario, List.of("Anna", "Bert"));

        assertEquals(2, world.getPlayers().size());
        assertEquals("Anna", world.getPlayer(0).getName());
        assertEquals(1, world.getPlayer(1).getId());
        assertEquals("Bert", world.getPlayer(1).getName());
        assertFalse("New players start with their starting transactions.",
                world.getTransactions(world.getPlayer(1)).isEmpty());

        try {
            ScenarioWorldInitializer.createWorld(scenario, List.of("Anna", "ANNA"));
            fail("Names that differ only in case are refused.");
        } catch (IllegalArgumentException expected) {
            // expected
        }
    }

    /**
     * Tests that the classpath scenario source also loads scenarios packaged in a JAR, where the
     * resources cannot be read as files.
     * @throws Exception if the JAR cannot be built or the scenario cannot be loaded.
     */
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

            ScenarioData expected = ScenarioDataLoader.load(scenarioDirectory(), "small_south_america");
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
    public void testMissingScenarioFileIsReported() throws Exception {
        Path temporaryDirectory = Files.createTempDirectory("freerails-scenario-missing-test");
        try {
            ScenarioDataLoader.load(temporaryDirectory.toFile(), "small_south_america");
            fail("Expected FileNotFoundException");
        } catch (FileNotFoundException expected) {
            assertEquals("Missing scenario file: engines.json", expected.getMessage());
        } finally {
            TestUtils.deleteDirectory(temporaryDirectory);
        }
    }

    /**
     * Performs scenario directory.
     * @return the result of scenario directory.
     * @throws URISyntaxException if the scenario directory operation fails.
     */
    private static File scenarioDirectory() throws URISyntaxException {
        return new File(ScenarioDataLoaderTest.class
                .getResource("/freerails/data/scenario/")
                .toURI());
    }
}
