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

import freerails.io.scenario.ScenarioFiles;
import freerails.model.WorldGenerator;
import freerails.model.simulation.Clock;
import freerails.model.world.World;
import freerails.server.storage.GameData;
import freerails.server.storage.PlayerAccount;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.GenericArrayType;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.lang.reflect.WildcardType;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Guards {@link GameArchive#FORMAT_VERSION}: describes the names of the files in a game file and the
 * structure of every FreeRails type written to them, and compares it with a golden file. When the
 * structure changes, the test fails until the format version is bumped and the golden file is
 * regenerated with {@code ./gradlew :core:test --tests freerails.io.game.GameFormatTest
 * -Dfreerails.updateSaveGameFormat=true}.
 *
 * <p>The types are the records in {@link StateFiles}, those for the scenario definitions
 * ({@code DefinitionFiles}), and the scenario settings, with all types they use.
 */
public class GameFormatTest {

    private static final String UPDATE_PROPERTY = "freerails.updateSaveGameFormat";
    private static final Path GOLDEN_FILE = Path.of("src", "test", "resources", "freerails", "io", "game",
            "game-format.txt");

    /**
     * Tests that the structure matches the golden file for the current format version.
     *
     * @throws Exception if the structure cannot be described or the golden file cannot be read
     */
    @Test
    public void testStructureMatchesFormatVersion() throws Exception {
        String actual = describeFormat();

        if (Boolean.getBoolean(UPDATE_PROPERTY)) {
            Files.createDirectories(GOLDEN_FILE.getParent());
            Files.writeString(GOLDEN_FILE, actual, StandardCharsets.UTF_8);
            return;
        }

        assertTrue(Files.isRegularFile(GOLDEN_FILE),
                "Missing " + GOLDEN_FILE + "; generate it with -D" + UPDATE_PROPERTY + "=true");
        String expected = Files.readString(GOLDEN_FILE, StandardCharsets.UTF_8).replace("\r\n", "\n");
        String message = expected.startsWith(formatHeader() + '\n')
                ? "The structure of game files changed. Bump GameArchive.FORMAT_VERSION and regenerate "
                        + GOLDEN_FILE + " with -D" + UPDATE_PROPERTY + "=true."
                : "GameArchive.FORMAT_VERSION changed. Regenerate " + GOLDEN_FILE
                        + " with -D" + UPDATE_PROPERTY + "=true.";
        assertEquals(expected, actual, message);
    }

    private static String formatHeader() {
        return "formatVersion=" + GameArchive.FORMAT_VERSION;
    }

    private static String describeFormat() throws IOException, ClassNotFoundException {
        StringBuilder description = new StringBuilder(formatHeader()).append("\n\nfiles\n");
        writtenFiles().forEach(name -> description.append("  ").append(name).append('\n'));
        for (Class<?> type : writtenTypes()) {
            description.append('\n');
            describe(type, description);
        }
        return description.toString();
    }

    /** Returns the names of the files in the game file of a saved game with one player. */
    private static Set<String> writtenFiles() throws IOException {
        World world = WorldGenerator.defaultWorld();
        world.addPlayer(WorldGenerator.TEST_PLAYER);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        GameArchive.write(out, GameData.ofGame(world,
                List.of(new PlayerAccount(WorldGenerator.TEST_PLAYER.getName()))), "test");
        Set<String> names = new TreeSet<>();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(out.toByteArray()))) {
            for (ZipEntry entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                names.add(entry.getName());
            }
        }
        return names;
    }

    /** Returns all FreeRails types that are written to game files, sorted by name. */
    private static Set<Class<?>> writtenTypes() throws ClassNotFoundException {
        Set<Class<?>> found = new TreeSet<>(Comparator.comparing(Class::getName));
        Deque<Type> pending = new ArrayDeque<>(List.of(StateFiles.class.getDeclaredClasses()));
        pending.addAll(List.of(Class.forName("freerails.io.scenario.DefinitionFiles").getDeclaredClasses()));
        // The clock in the scenario settings is written as the record for it.
        found.add(Clock.class);
        for (Class<?> nested : ScenarioFiles.class.getDeclaredClasses()) {
            if (nested.isRecord()) {
                pending.add(nested);
            }
        }
        while (!pending.isEmpty()) {
            switch (pending.remove()) {
                case Class<?> type when type.isArray() -> pending.add(type.getComponentType());
                case Class<?> type -> {
                    if (type.getName().startsWith("freerails.") && found.add(type) && !type.isEnum()) {
                        if (type.getSuperclass() != null) {
                            pending.add(type.getSuperclass());
                        }
                        writtenFields(type).forEach(field -> pending.add(field.getGenericType()));
                    }
                }
                case ParameterizedType type -> {
                    pending.add(type.getRawType());
                    pending.addAll(List.of(type.getActualTypeArguments()));
                }
                case GenericArrayType type -> pending.add(type.getGenericComponentType());
                case WildcardType type -> pending.addAll(List.of(type.getUpperBounds()));
                default -> {
                    // A type variable stands for a type that is found where it is used.
                }
            }
        }
        found.remove(Clock.class);
        return found;
    }

    /** Returns the fields of a type that Gson writes, sorted by name. */
    private static List<Field> writtenFields(Class<?> type) {
        return Stream.of(type.getDeclaredFields())
                .filter(field -> !field.isSynthetic() && !Modifier.isStatic(field.getModifiers())
                        && !Modifier.isTransient(field.getModifiers()))
                .sorted(Comparator.comparing(Field::getName)).toList();
    }

    private static void describe(Class<?> type, StringBuilder out) {
        if (type.isEnum()) {
            out.append("enum ").append(type.getName()).append('\n');
            for (Object constant : type.getEnumConstants()) {
                out.append("  ").append(((Enum<?>) constant).name()).append('\n');
            }
            return;
        }
        out.append(type.isRecord() ? "record " : "class ").append(type.getName());
        if (!type.isRecord() && type.getSuperclass() != null && type.getSuperclass() != Object.class) {
            out.append(" extends ").append(type.getSuperclass().getName());
        }
        out.append('\n');
        for (Field field : writtenFields(type)) {
            out.append("  ").append(field.getName()).append(": ")
                    .append(field.getGenericType().getTypeName()).append('\n');
        }
    }
}
