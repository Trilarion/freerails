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
 * Contains the entry point of the desktop application, {@code freerails.desktop.Start}, which
 * composes the JavaFX client with the {@code io} implementations and, if the player hosts a game,
 * an embedded server run by the {@code freerails.app.ServerRunner}. Every other package may be
 * used from here; no other package uses this one.
 *
 * @see <a href="https://github.com/Trilarion/freerails/blob/master/docs/design/architecture_client.md">Package responsibilities and contracts</a>
 */
package freerails.desktop;
