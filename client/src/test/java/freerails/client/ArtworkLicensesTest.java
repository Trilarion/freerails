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

package freerails.client;

import org.junit.jupiter.api.Test;


import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests the records of the authors and licenses of the graphics and sounds, the files
 * {@code licenses.info}. Their format is described in {@code docs/design/artwork.md}.
 */
public class ArtworkLicensesTest {

    private static final Path REPOSITORY = Path.of("..").toAbsolutePath().normalize();
    /** The folders with artwork; the tests of the core have an image too, but it is not artwork of the game. */
    private static final List<Path> ROOTS = List.of(REPOSITORY.resolve("client/src"),
            REPOSITORY.resolve("core/src/main"), REPOSITORY.resolve("docs"));
    private static final Pattern ARTWORK =
            Pattern.compile(".*\\.(png|jpe?g|gif|svg|ico|icns|wav|ogg|mp3|ttf|otf)", Pattern.CASE_INSENSITIVE);
    private static final Set<String> REQUIRED = Set.of("Files", "Title", "Author", "Source", "License");
    private static final Set<String> OPTIONAL = Set.of("Changes", "Permission", "Note");
    private static final String UNKNOWN = "unknown";

    /**
     * An entry of a {@code licenses.info}.
     *
     * @param file the file with the entry
     * @param fields the values by the names of the fields
     */
    private record Entry(Path file, Map<String, String> fields) {

        /** Returns whether one of the patterns of the entry fits to a file. */
        private boolean covers(Path artwork) {
            String name = file.getParent().relativize(artwork).toString().replace('\\', '/');
            return artwork.startsWith(file.getParent()) && patterns().anyMatch(pattern -> fits(pattern, name));
        }

        /** Returns the patterns for the names of the files, relative to the folder of the entry. */
        private Stream<String> patterns() {
            return Stream.of(fields.getOrDefault("Files", "").split(",")).map(String::trim);
        }

        /** Returns whether a pattern, in which * stands for any part of a file name, fits to a name. */
        private static boolean fits(String pattern, String name) {
            return name.matches(Stream.of(pattern.split("\\*", -1)).map(Pattern::quote)
                    .collect(Collectors.joining("[^/]*")));
        }

        @Override
        public String toString() {
            return REPOSITORY.relativize(file) + ": " + fields.getOrDefault("Title", "without title");
        }
    }

    /** Every image and sound has exactly one entry. */
    @Test
    public void testEveryFileHasOneEntry() throws IOException {
        List<Entry> entries = entries();
        List<String> problems = new ArrayList<>();
        List<Path> artwork = files(ARTWORK);
        for (Path file : artwork) {
            long count = entries.stream().filter(entry -> entry.covers(file)).count();
            if (count != 1) {
                problems.add(REPOSITORY.relativize(file) + " has " + count + " entries");
            }
        }
        assertFalse(artwork.isEmpty());
        assertEquals(List.of(), problems);
    }

    /** The entries have all required fields and no others than the known ones. */
    @Test
    public void testEntriesAreComplete() throws IOException {
        List<String> problems = new ArrayList<>();
        for (Entry entry : entries()) {
            for (String field : REQUIRED) {
                if (entry.fields().getOrDefault(field, "").isBlank()) {
                    problems.add(entry + " lacks " + field);
                }
            }
            for (String field : entry.fields().keySet()) {
                if (!REQUIRED.contains(field) && !OPTIONAL.contains(field)) {
                    problems.add(entry + " has the unknown field " + field);
                }
            }
        }
        assertEquals(List.of(), problems);
    }

    /** Every file name or pattern of an entry fits to a file that exists. */
    @Test
    public void testEntriesNameExistingFiles() throws IOException {
        List<Path> artwork = files(ARTWORK);
        List<String> problems = new ArrayList<>();
        for (Entry entry : entries()) {
            entry.patterns().filter(pattern -> artwork.stream()
                            .filter(file -> file.startsWith(entry.file().getParent()))
                            .map(file -> entry.file().getParent().relativize(file).toString().replace('\\', '/'))
                            .noneMatch(name -> Entry.fits(pattern, name)))
                    .forEach(pattern -> problems.add(entry + " names " + pattern + ", which does not exist"));
        }
        assertEquals(List.of(), problems);
    }

    /** The license of all artwork is known. */
    @Test
    public void testNoUnknownLicense() throws IOException {
        List<String> problems = entries().stream()
                .filter(entry -> entry.fields().getOrDefault("License", "").equalsIgnoreCase(UNKNOWN))
                .map(Entry::toString).toList();
        assertEquals(List.of(), problems);
    }

    /** The credits in the manual name the authors and sources of all works that require attribution. */
    @Test
    public void testCreditsNameTheAuthors() throws IOException {
        String credits = Files.readString(REPOSITORY.resolve("docs/manual/credits.md"));
        List<String> problems = new ArrayList<>();
        for (Entry entry : entries()) {
            String source = entry.fields().getOrDefault("Source", "").split(" ")[0];
            if (entry.fields().getOrDefault("License", "").startsWith("CC-BY")
                    && !(credits.contains(entry.fields().get("Author")) && credits.contains(source))) {
                problems.add(entry + " is not in the credits");
            }
        }
        assertEquals(List.of(), problems);
    }

    /** Reads all entries. */
    private static List<Entry> entries() throws IOException {
        List<Entry> entries = new ArrayList<>();
        for (Path file : files(Pattern.compile("licenses\\.info"))) {
            // Git may write the files with the line ends of Windows.
            String text = Files.readString(file).replace("\r\n", "\n");
            for (String block : text.strip().split("\n\\s*\n")) {
                Map<String, String> fields = new LinkedHashMap<>();
                for (String line : block.lines().toList()) {
                    int colon = line.indexOf(':');
                    assertTrue(colon > 0, file + ": no field in \"" + line + "\"");
                    assertNull(fields.put(line.substring(0, colon).trim(), line.substring(colon + 1).trim()),
                            file + ": a field twice in " + block);
                }
                entries.add(new Entry(file, fields));
            }
        }
        return entries;
    }

    /** Returns all files in the folders with artwork whose names fit to a pattern. */
    private static List<Path> files(Pattern name) throws IOException {
        Set<Path> found = new HashSet<>();
        for (Path root : ROOTS) {
            try (Stream<Path> files = Files.walk(root)) {
                files.filter(file -> name.matcher(file.getFileName().toString()).matches()).forEach(found::add);
            }
        }
        return found.stream().sorted().toList();
    }
}
