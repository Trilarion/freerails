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

import freerails.model.scenario.ScenarioData;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Function;

/**
 * Loads scenario definitions from the built-in classpath resources. The
 * resources are read as streams, so this works both from a directory and from
 * inside a JAR.
 */
public final class ClasspathScenarioSource {

    private static final List<String> SCENARIO_NAMES = List.of("South America", "Small South America");
    private static final String SCENARIO_RESOURCE_PATH = "freerails/data/scenario/";

    private final Function<String, InputStream> opener;

    /**
     * Creates a source that reads the scenarios bundled with the application.
     */
    public ClasspathScenarioSource() {
        // Through the class, because in a named module only the class may read the module's own resources.
        this.opener = path -> ClasspathScenarioSource.class.getResourceAsStream('/' + path);
    }

    /**
     * Creates a source that reads the scenario resources through the specified
     * class loader.
     *
     * @param classLoader the class loader holding the scenario resources
     */
    ClasspathScenarioSource(ClassLoader classLoader) {
        Objects.requireNonNull(classLoader, "classLoader");
        this.opener = classLoader::getResourceAsStream;
    }

    /**
     * Returns the names of the scenarios available in the built-in resources.
     *
     * @return the available scenario names
     */
    public List<String> names() {
        return SCENARIO_NAMES;
    }

    /**
     * Returns the resource of a scenario file. The scenarios share their definitions, but each has
     * a map and cities of its own.
     *
     * @param mapName normalized map name, for example {@code south_america}
     * @param file the name of the scenario file
     * @return the name of the resource
     */
    private static String resourceName(String mapName, String file) {
        return file.equals(ScenarioFiles.MAP_FILE) || file.equals(ScenarioFiles.CITIES_FILE)
                ? mapName + '_' + file : file;
    }

    /**
     * Loads a scenario by its displayed name.
     *
     * @param name the scenario name, for example {@code South America}
     * @return the loaded scenario configuration
     * @throws IOException if the scenario is unknown or its resources cannot be located or loaded
     */
    public ScenarioData load(String name) throws IOException {
        if (!SCENARIO_NAMES.contains(name)) {
            throw new IOException("Unknown scenario: " + name);
        }
        String mapName = name.toLowerCase(Locale.ROOT).replace(' ', '_');
        return ScenarioFiles.load(file -> opener.apply(SCENARIO_RESOURCE_PATH + resourceName(mapName, file)));
    }
}
