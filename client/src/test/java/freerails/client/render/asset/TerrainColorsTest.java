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
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */

package freerails.client.render.asset;

import freerails.io.scenario.ClasspathScenarioSource;
import freerails.model.terrain.Terrain;
import freerails.util.color.ARGBColor;
import org.junit.jupiter.api.Test;


import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Tests loading of the overview map terrain colors.
 */
public class TerrainColorsTest {

    /**
     * Tests that the bundled colors name exactly the bundled terrain types.
     *
     * @throws Exception if the resources cannot be loaded
     */
    @Test
    public void testBundledColorsCoverEveryBundledTerrainType() throws Exception {
        Set<String> terrainNames = new ClasspathScenarioSource().load("South America").terrainTypes().stream()
                .map(Terrain::getName)
                .collect(Collectors.toSet());

        Map<String, ARGBColor> colors;
        try (InputStream in = getClass().getResourceAsStream("/freerails/client/terrain_colors.json")) {
            assertNotNull(in);
            colors = TerrainColors.load(in);
        }

        assertEquals(terrainNames, colors.keySet());
    }

    /**
     * Tests that a color is parsed from its hexadecimal ARGB form.
     *
     * @throws IOException if the colors cannot be read
     */
    @Test
    public void testParsesHexColorsKeyedByName() throws IOException {
        InputStream in = new ByteArrayInputStream("{\"Clear\": \"#ff00b400\"}".getBytes(StandardCharsets.UTF_8));

        Map<String, ARGBColor> colors = TerrainColors.load(in);

        assertEquals(0xff00b400, colors.get("Clear").getARGB());
    }

    /**
     * Tests that malformed or empty input is reported as an I/O error.
     */
    @Test
    public void testRejectsMalformedAndEmptyInput() {
        for (String json : new String[]{"{\"Clear\": ", ""}) {
            InputStream in = new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8));
            try {
                TerrainColors.load(in);
                fail("Expected IOException for: " + json);
            } catch (IOException expected) {
                // expected
            }
        }
    }
}
