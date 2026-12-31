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

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import freerails.model.cargo.Cargo;
import freerails.model.city.City;
import freerails.model.economy.Sentiment;
import freerails.model.game.Rules;
import freerails.model.simulation.Clock;
import freerails.model.terrain.Terrain;
import freerails.model.track.TrackType;
import freerails.model.train.Engine;
import freerails.util.Identifiable;
import freerails.util.TestUtils;
import freerails.util.geometry.IntArray2D;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests that the definitions keep everything the scenario files say, and that they say everything. */
public class DefinitionFilesTest {

    private static final Map<String, Class<? extends Identifiable>> SETS = new LinkedHashMap<>(Map.of(
            "engines", Engine.class, "cargo_types", Cargo.class, "terrain_types", Terrain.class,
            "track_types", TrackType.class, "sentiments", Sentiment.class,
            "south_america_cities", City.class, "small_south_america_cities", City.class));
    private static final Map<String, Class<?>> VALUES = Map.of("rules", Rules.class,
            "south_america_map", IntArray2D.class, "small_south_america_map", IntArray2D.class);
    /** The properties that a file may leave out. */
    private static final Set<String> OPTIONAL = Set.of("industryBuildCost", "variants");

    /** Tests that each bundled file has the same content after it was read and written again. */
    @Test
    public void testBundledFilesSurviveReadingAndWriting() throws IOException {
        for (var file : SETS.entrySet()) {
            Object read = ScenarioJson.loadSet(open(file.getKey()), file.getValue());
            assertEquals(normalize(parse(file.getKey())), normalize(written(read)), file.getKey());
        }
        for (var file : VALUES.entrySet()) {
            Object read = ScenarioJson.load(open(file.getKey()), file.getValue());
            assertEquals(parse(file.getKey()), written(read), file.getKey());
        }
    }

    /** Tests that a definition without one of its properties is refused with the name of the property. */
    @Test
    public void testMissingPropertiesAreRefused() throws IOException {
        for (var file : SETS.entrySet()) {
            JsonObject definition = parse(file.getKey()).getAsJsonArray().get(0).getAsJsonObject();
            for (String property : List.copyOf(definition.keySet())) {
                JsonObject incomplete = definition.deepCopy();
                incomplete.remove(property);
                JsonArray array = new JsonArray();
                array.add(incomplete);
                if (OPTIONAL.contains(property)) {
                    assertEquals(1, ScenarioJson.loadSet(stream(array), file.getValue()).size());
                } else {
                    assertMissing(property, () -> ScenarioJson.loadSet(stream(array), file.getValue()));
                }
            }
        }
        for (var file : Map.of("rules", Rules.class, "small_south_america_map", IntArray2D.class).entrySet()) {
            for (String property : parse(file.getKey()).getAsJsonObject().keySet()) {
                JsonObject incomplete = parse(file.getKey()).getAsJsonObject();
                incomplete.remove(property);
                assertMissing(property, () -> ScenarioJson.load(stream(incomplete), file.getValue()));
            }
        }
        assertMissing("currentTime", () -> ScenarioJson.load(
                stream(JsonParser.parseString("{\"startYear\": 1840, \"ticksPerYear\": 1200}")), Clock.class));
    }

    /** Tests that an error names the definition. */
    @Test
    public void testErrorsNameTheDefinition() {
        String message = TestUtils.assertThrows(IOException.class, () -> ScenarioJson.loadSet(
                stream(JsonParser.parseString("[{\"id\": 5, \"name\": \"Test\", \"price\": 1, \"upkeep\": 1, "
                        + "\"maximumThrust\": 1}]")), Engine.class)).getMessage();
        assertTrue(message.contains("engine 5: maximumSpeed is missing"), message);
    }

    /** Tests that a map whose size does not match its tiles is refused. */
    @Test
    public void testMapOfAnotherSizeIsRefused() {
        TestUtils.assertThrows(IOException.class, () -> ScenarioJson.load(
                stream(JsonParser.parseString("{\"width\": 2, \"height\": 2, \"values\": [0, 0, 0]}")),
                IntArray2D.class));
    }

    private static void assertMissing(String property, TestUtils.FailingRunnable load) {
        String message = TestUtils.assertThrows(IOException.class, load).getMessage();
        assertTrue(message.contains(property + " is missing"), message);
    }

    private static JsonElement written(Object value) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ScenarioJson.save(out, value);
        return JsonParser.parseString(out.toString(StandardCharsets.UTF_8));
    }

    private static InputStream open(String name) {
        return DefinitionFilesTest.class.getResourceAsStream("/freerails/data/scenario/" + name + ".json");
    }

    private static JsonElement parse(String name) throws IOException {
        try (InputStream in = open(name)) {
            return JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    private static InputStream stream(JsonElement json) {
        return new ByteArrayInputStream(json.toString().getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Brings the definitions of a file in an order that does not depend on how they were written, and
     * adds the default number of variants to terrain types.
     *
     * @param json the JSON of the file
     * @return the definitions, ordered by id, with ordered lists of texts
     */
    private static List<JsonElement> normalize(JsonElement json) {
        List<JsonElement> definitions = new ArrayList<>(json.getAsJsonArray().asList());
        definitions.sort(Comparator.comparingInt(definition -> definition.getAsJsonObject().get("id").getAsInt()));
        for (JsonElement element : definitions) {
            JsonObject definition = element.getAsJsonObject();
            if (definition.has("productions") && !definition.has("variants")) {
                definition.addProperty("variants", 1);
            }
            for (var property : definition.entrySet()) {
                // The order of texts, such as track configurations, has no meaning.
                if (property.getValue() instanceof JsonArray array && !array.isEmpty()
                        && array.get(0).isJsonPrimitive()) {
                    array.asList().sort(Comparator.comparing(JsonElement::getAsString));
                }
            }
        }
        return definitions;
    }
}
