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

package freerails.client.viewmodel;

import freerails.client.i18n.Messages;

import java.nio.file.Path;
import java.util.Objects;

/**
 * What the user can read about the program.
 *
 * @param version the version
 * @param revision the revision of the source code it was built from
 * @param logFile the log file
 */
public record ProgramInfo(String version, String revision, Path logFile) {

    /** The address of the project. */
    public static final String PROJECT_ADDRESS = "https://github.com/Trilarion/freerails";

    /**
     * Creates the information.
     *
     * @throws NullPointerException if any argument is null
     */
    public ProgramInfo {
        Objects.requireNonNull(version, "version");
        Objects.requireNonNull(revision, "revision");
        Objects.requireNonNull(logFile, "logFile");
    }

    /**
     * Returns the version as the launcher shows it.
     *
     * @return the text
     */
    public String versionText() {
        return Messages.text("about.version", version);
    }

    /**
     * Returns the version with the revision, for reports of errors.
     *
     * @return the text
     */
    public String detailedVersionText() {
        return Messages.text("about.version.detailed", version, revision);
    }
}
