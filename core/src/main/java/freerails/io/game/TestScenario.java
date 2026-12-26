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

import freerails.server.storage.GameData;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * The bundled test scenario. <strong>It is only for testing the game and must not be part of a build
 * that is released</strong>: the Gradle build leaves its game file, {@code test_scenario.freerails.zip}
 * in the resources next to the scenarios, out of every distribution. Without the file the scenario is
 * not offered.
 * <p>
 * Unlike the other bundled scenarios it is a game in progress, with stations and many moving
 * trains; a new game starts from this position. {@code TestScenarioBuilder} in the tests builds it.
 */
final class TestScenario {

    /** The name the players see. */
    static final String NAME = "Test Scenario (only for testing)";
    static final String RESOURCE = "/freerails/data/scenario/test_scenario.freerails.zip";

    /** Prevents instantiation of this utility class. */
    private TestScenario() {}

    /**
     * Returns whether this build contains the test scenario.
     *
     * @return whether its game file exists
     */
    static boolean isIncluded() {
        return TestScenario.class.getResource(RESOURCE) != null;
    }

    /**
     * Loads the test scenario.
     *
     * @param build description of this build, for the message about a file of another format
     * @return the game in progress
     * @throws IOException if the game file is missing or cannot be read
     */
    static GameData load(String build) throws IOException {
        // A zip file is read from a file, but the resource may be inside a jar.
        Path file = Files.createTempFile("freerails-test-scenario", ".tmp");
        try (InputStream in = TestScenario.class.getResourceAsStream(RESOURCE)) {
            if (in == null) {
                throw new FileNotFoundException("This build does not contain the test scenario.");
            }
            Files.copy(in, file, StandardCopyOption.REPLACE_EXISTING);
            return GameArchive.read(file, build);
        } finally {
            Files.deleteIfExists(file);
        }
    }
}
