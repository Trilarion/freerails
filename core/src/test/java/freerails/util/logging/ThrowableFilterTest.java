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

package freerails.util.logging;




import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Properties;
import org.junit.jupiter.api.Test;

import org.tinylog.configuration.ServiceLoader;
import org.tinylog.throwable.ThrowableFilter;
import org.tinylog.throwable.ThrowableData;
import org.tinylog.throwable.ThrowableWrapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/** Tests the stack-trace filtering used by the configured logger. */
public class ThrowableFilterTest {

    /** Removes configured runtime and dependency frames while retaining application frames. */
    @Test
    public void removesConfiguredPrefixesAndRetainsOtherFrames() throws IOException {
        RuntimeException exception = new RuntimeException("failure");
        exception.setStackTrace(new StackTraceElement[] {
                frame("freerails.desktop.Start", "main"),
                frame("java.lang.Thread", "run"),
                frame("com.google.gson.JsonParser", "parse"),
                frame("org.jetbrains.annotations.NotNull", "value"),
                frame("com.example.Library", "execute")
        });

        ThrowableData filtered = filter(exception);

        assertEquals("failure", filtered.getMessage());
        assertEquals(List.of(
                frame("freerails.desktop.Start", "main"),
                frame("com.example.Library", "execute")), filtered.getStackTrace());
    }

    /** Applies the configured prefix filtering to causes and suppressed exceptions. */
    @Test
    public void filtersCauseAndSuppressedTracesRecursively() throws IOException {
        RuntimeException cause = new RuntimeException("cause");
        cause.setStackTrace(new StackTraceElement[] {
                frame("java.lang.Thread", "run"),
                frame("freerails.Server", "start")
        });
        RuntimeException exception = new RuntimeException("failure", cause);
        exception.setStackTrace(new StackTraceElement[] {
                frame("freerails.Client", "connect"),
                frame("jdk.internal.reflect.NativeMethodAccessorImpl", "invoke")
        });
        IOException suppressed = new IOException("suppressed");
        suppressed.setStackTrace(new StackTraceElement[] {
                frame("org.tinylog.Logger", "error"),
                frame("freerails.Client", "close")
        });
        exception.addSuppressed(suppressed);

        ThrowableData filtered = filter(exception);

        assertEquals("failure", filtered.getMessage());
        assertEquals(List.of(frame("freerails.Client", "connect")), filtered.getStackTrace());
        assertEquals("cause", filtered.getCause().getMessage());
        assertEquals(List.of(frame("freerails.Server", "start")),
                filtered.getCause().getStackTrace());
        assertEquals(1, filtered.getSuppressed().size());
        assertEquals("suppressed", filtered.getSuppressed().getFirst().getMessage());
        assertEquals(List.of(frame("freerails.Client", "close")),
                filtered.getSuppressed().getFirst().getStackTrace());
        assertEquals(RuntimeException.class.getName(), filtered.getClassName());
    }

    /** Applies tinylog's configured built-in filter to a throwable. */
    private static ThrowableData filter(Throwable throwable) throws IOException {
        Properties properties = new Properties();
        try (InputStream input = ThrowableFilterTest.class.getResourceAsStream("/tinylog.properties")) {
            if (input == null) {
                throw new IOException("Could not load tinylog.properties.");
            }
            properties.load(input);
        }
        String configuration = properties.getProperty("writerFile.exception");
        assertNotNull(configuration);
        List<ThrowableFilter> filters =
                new ServiceLoader<>(ThrowableFilter.class, String.class).createList(configuration);
        assertEquals(1, filters.size());
        return filters.getFirst().filter(new ThrowableWrapper(throwable));
    }

    /** Creates a stack-trace frame for a test class and method. */
    private static StackTraceElement frame(String className, String methodName) {
        return new StackTraceElement(className, methodName, className + ".java", 1);
    }
}
