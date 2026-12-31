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

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Runs {@link ModuleResourceCheck} inside the module {@code freerails.client} on the module path,
 * as {@code distZip} and {@code jpackage} run the client. The other tests run on the class path,
 * where the encapsulation of modules does not apply, so only this test finds a resource or a
 * reflective access that the module blocks. It also checks that the modules of the client resolve.
 */
public class ModulePathClientTest {

    /**
     * Tests that the client reads its resources as a module.
     * @throws Exception if the process fails
     */
    @Test
    public void testClientResourcesAreFoundAsAModule() throws Exception {
        String modulePath = System.getProperty("freerails.modulePath");
        String testClasses = System.getProperty("freerails.testClasses");
        assertNotNull(modulePath, "The build passes the module path.");
        Process process = new ProcessBuilder(
                Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "--module-path", modulePath,
                "--patch-module", "freerails.client=" + testClasses,
                "--add-modules", "freerails.client",
                "--add-reads", "freerails.client=ALL-UNNAMED",
                "--module", "freerails.client/freerails.client.ModuleResourceCheck")
                .redirectErrorStream(true)
                .start();
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        assertTrue(process.waitFor(60, TimeUnit.SECONDS), "The check did not end.");
        assertEquals(0, process.exitValue(), output);
        assertTrue(output.contains("Resources found."), output);
    }
}
