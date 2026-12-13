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

/**
 * Contains the entry point of the headless server, {@link freerails.app.ServerMain}, the
 * {@link freerails.app.ServerRunner} that runs a server for it and for the desktop application,
 * the {@link freerails.app.UserDataFolder} with the user's files, and the generated build
 * {@link freerails.app.Version}. It may use every package of the core, but not the client; no
 * other package uses this one except {@code freerails.desktop}, the entry point of the desktop
 * application.
 *
 * @see <a href="https://github.com/Trilarion/freerails/blob/master/docs/design/architecture_core.md">Package responsibilities and contracts</a>
 */
package freerails.app;
