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

package freerails.util;

import freerails.util.geometry.IntPoint2D;
import freerails.util.json.JsonFiles;
import freerails.util.geometry.Segment;
import freerails.util.serialization.SerializationUtils;
import org.junit.jupiter.api.Assertions;


import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.Serializable;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.stream.Stream;


/**
 * Utils for testing.
 */
public final class TestUtils {

    /**
     * Creates a test utils.
     */
    private TestUtils() {}

    /**
     * Opens a classpath resource, loads a value from it and closes it.
     *
     * @param path absolute resource path, for example {@code /freerails/data/scenario/rules.json}
     * @param loader loads the value from the opened stream
     * @param <E> result type
     * @return the loaded value
     * @throws IOException if the resource is missing or cannot be read
     */
    public static <E> E loadResource(String path, JsonFiles.StreamLoader<E> loader) throws IOException {
        try (InputStream in = TestUtils.class.getResourceAsStream(path)) {
            if (in == null) {
                throw new FileNotFoundException("Missing resource " + path);
            }
            return loader.load(in);
        }
    }

    /**
     * Asserts clone by serialization behaves well.
     * @param serializable the serializable to use in the test.
     */
    public static void assertCloneBySerializationBehavesWell(Serializable serializable) {
        Assertions.assertEquals(serializable, serializable);
        Serializable copy = SerializationUtils.cloneBySerialisation(serializable);
        Assertions.assertEquals(copy, copy);
        Assertions.assertEquals(serializable, copy);

        Assertions.assertEquals(serializable.hashCode(), copy.hashCode());
    }

    /**
     * Asserts unequal and no hashcode collision.
     * @param a the a to use in the test.
     * @param b the b to use in the test.
     */
    public static void assertUnequalAndNoHashcodeCollision(Object a, Object b) {
        Assertions.assertNotEquals(a, b);
        Assertions.assertNotEquals(a.hashCode(), b.hashCode());
    }

    /**
     * Asserts throws.
     * @param action the action to use in the test.
     */
    public static void assertThrows(FailingRunnable action) {
        try {
            action.run();
        } catch (Exception e) {
            return;
        }
        // nothing thrown, we fail
        Assertions.fail();
    }

    /**
     * Asserts that an action throws the expected exception type.
     * @param expectedException the expected exception class.
     * @param action the action to use in the test.
     * @param <T> the expected exception type.
     * @return the thrown exception.
     */
    public static <T extends Throwable> T assertThrows(Class<T> expectedException, FailingRunnable action) {
        return Assertions.assertThrows(expectedException, action::run);
    }

    /**
     * Asserts line segment equals.
     * @param a the a to use in the test.
     * @param b the b to use in the test.
     * @param segment the segment to use in the test.
     */
    public static void assertLineSegmentEquals(IntPoint2D a, IntPoint2D b, Segment segment) {
        Assertions.assertEquals(segment, new Segment(a, b));
    }

    /**
     * Provides test support for failing runnable.
     */
    public @FunctionalInterface interface FailingRunnable {
        /**
         * Provides test support for failing runnable.
         */
        void run() throws Exception;
    }

    /**
     * Deletes a directory and everything in it. Does nothing if the directory does not exist.
     *
     * @param directory directory to delete
     * @throws IOException if a file or directory cannot be deleted
     */
    public static void deleteDirectory(Path directory) throws IOException {
        if (!Files.exists(directory)) {
            return;
        }
        try (Stream<Path> paths = Files.walk(directory)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.delete(path);
            }
        }
    }
}
