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

package freerails.client.i18n;

import freerails.client.settings.Language;
import freerails.io.scenario.ClasspathScenarioSource;
import freerails.model.scenario.ScenarioWorldInitializer;
import freerails.model.track.TrackCategory;
import freerails.model.world.World;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Tests the files with the texts: that they fit to each other, to the code, and to the scenarios.
 * Translators change them outside the project, so mistakes have to be found here.
 */
public class TranslationFilesTest {

    private static final Path SOURCES = Path.of("src", "main", "java");
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{(\\d+)");
    /** A string in the code that looks like a key. */
    private static final Pattern KEY = Pattern.compile("\"([a-z0-9_]+(?:\\.[a-z0-9_]+)+)\"");
    private static final Pattern LOOKUP = Pattern.compile("Messages\\.text\\(\\s*\"([^\"]+)\"");

    /** Every translation has only keys of the English texts and the same placeholders. */
    @Test
    public void testTranslationsFitToTheEnglishTexts() throws IOException {
        Map<String, String> english = read("");
        List<String> problems = new ArrayList<>();
        for (String language : translations()) {
            read("_" + language).forEach((key, text) -> {
                if (!english.containsKey(key)) {
                    problems.add(language + ": unknown key " + key);
                } else if (!placeholders(text).equals(placeholders(english.get(key)))) {
                    problems.add(language + ": other placeholders in " + key);
                }
            });
        }
        assertEquals(List.of(), problems);
    }

    /** Every text with placeholders is a valid pattern, in which apostrophes are written twice. */
    @Test
    public void testPatternsAreValid() throws IOException {
        List<String> suffixes = new ArrayList<>(List.of(""));
        translations().forEach(language -> suffixes.add("_" + language));
        List<String> problems = new ArrayList<>();
        for (String suffix : suffixes) {
            read(suffix).forEach((key, text) -> {
                boolean pattern = !placeholders(text).isEmpty();
                if (pattern && text.replace("''", "").contains("'")) {
                    problems.add("single apostrophe in " + key + suffix);
                } else if (!pattern && text.contains("''")) {
                    problems.add("double apostrophe in a text without placeholders in " + key + suffix);
                }
                try {
                    new MessageFormat(pattern ? text : "");
                } catch (IllegalArgumentException e) {
                    problems.add("invalid pattern in " + key + suffix);
                }
            });
        }
        assertEquals(List.of(), problems);
    }

    /** The code uses every text and no unknown one. */
    @Test
    public void testKeysFitToTheCode() throws IOException {
        Set<String> strings = new TreeSet<>();
        Set<String> lookedUp = new TreeSet<>();
        try (Stream<Path> files = Files.walk(SOURCES)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
                String code = Files.readString(file);
                KEY.matcher(code).results().forEach(match -> strings.add(match.group(1)));
                LOOKUP.matcher(code).results().forEach(match -> lookedUp.add(match.group(1)));
            }
        }
        Set<String> keys = read("").keySet();
        Set<String> unknown = new TreeSet<>(lookedUp);
        unknown.removeAll(keys);
        assertEquals(Set.of(), unknown, "Keys without a text");
        // The names of the scenarios are looked up by keys that are made from the names.
        Set<String> unused = new TreeSet<>(keys);
        unused.removeAll(strings);
        unused.removeIf(key -> key.startsWith("name."));
        assertEquals(Set.of(), unused, "Texts that the code does not use");
    }

    /** The scenarios of the game have no name without a text, and no such text is left over. */
    @Test
    public void testNamesOfTheScenarios() throws IOException {
        Set<String> names = new TreeSet<>();
        ClasspathScenarioSource scenarios = new ClasspathScenarioSource();
        for (String scenario : scenarios.names()) {
            World world = ScenarioWorldInitializer.createWorld(scenarios.load(scenario), List.of("Player"));
            world.getCargos().forEach(cargo -> names.add("name.cargo." + ScenarioNames.keyOf(cargo.getName())));
            world.getEngines().forEach(engine -> names.add("name.engine." + ScenarioNames.keyOf(engine.getName())));
            world.getTerrains().forEach(terrain ->
                    names.add("name.terrain." + ScenarioNames.keyOf(terrain.getName())));
            world.getTrackTypes().forEach(track -> {
                names.add("name.track." + ScenarioNames.keyOf(track.getName()));
                if (track.getCategory() == TrackCategory.STATION) {
                    names.add("name.station." + ScenarioNames.keyOf(track.getName()));
                }
            });
        }
        Set<String> texts = new TreeSet<>(read("").keySet());
        texts.removeIf(key -> !key.startsWith("name."));
        assertEquals(texts, names);
    }

    /** Every language of the settings has a file with texts. */
    @Test
    public void testEveryLanguageHasTexts() throws IOException {
        for (String language : translations()) {
            assertFalse(read("_" + language).isEmpty(), language);
        }
    }

    /**
     * Returns the languages besides English.
     *
     * @return the language codes
     */
    private static List<String> translations() {
        return Stream.of(Language.values()).filter(language -> language != Language.SYSTEM)
                .map(language -> language.localeFor(Locale.ROOT).getLanguage())
                .filter(language -> !language.equals("en")).toList();
    }

    /**
     * Returns the numbers of the placeholders of a text.
     *
     * @param text the text
     * @return the numbers
     */
    private static Set<String> placeholders(String text) {
        Set<String> numbers = new TreeSet<>();
        Matcher matcher = PLACEHOLDER.matcher(text);
        while (matcher.find()) {
            numbers.add(matcher.group(1));
        }
        return numbers;
    }

    /**
     * Reads a file with texts, which must be UTF-8.
     *
     * @param suffix the part of the file's name after "messages", such as "_de"
     * @return the texts by key
     * @throws IOException if the file cannot be read
     */
    private static Map<String, String> read(String suffix) throws IOException {
        Properties properties = new Properties();
        try (InputStream stream = Objects.requireNonNull(
                Messages.class.getResourceAsStream("messages" + suffix + ".properties"), suffix);
             Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8.newDecoder()
                     .onMalformedInput(CodingErrorAction.REPORT))) {
            properties.load(reader);
        }
        Map<String, String> texts = new TreeMap<>();
        properties.forEach((key, text) -> texts.put((String) key, (String) text));
        return texts;
    }
}
