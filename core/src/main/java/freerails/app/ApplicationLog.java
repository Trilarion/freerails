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

package freerails.app;

import org.tinylog.provider.ProviderRegistry;

/**
 * Closes the log of the application. The logging library does not do this by itself
 * ({@code autoshutdown} in {@code tinylog.properties}): it would use a shutdown hook of its own, which
 * runs at the same time as ours and could close the log before our last entries.
 */
public final class ApplicationLog {

    /** Prevents construction of this utility class. */
    private ApplicationLog() {}

    /**
     * Runs the last work of the program and then closes the log, also if the work fails. Nothing can be
     * logged afterwards, so only the shutdown hook of the program uses it.
     *
     * @param lastWork what is still to be done and may log
     */
    public static void closeAfter(Runnable lastWork) {
        try {
            lastWork.run();
        } finally {
            try {
                ProviderRegistry.getLoggingProvider().shutdown();
            } catch (InterruptedException e) {
                // The program ends anyway, and there is no log left to report it to.
                Thread.currentThread().interrupt();
            }
        }
    }
}
