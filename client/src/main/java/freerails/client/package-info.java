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
 * The JavaFX desktop client, split by layer: the views in {@code view}, their
 * presentation state and formatting in {@code viewmodel}, the operations on the game in
 * {@code service}, the Java2D drawing of the map in {@code render}, the connection to
 * the server with the local copy of the game in {@code session}, and the user's settings in
 * {@code settings}. {@link freerails.client.ClientApplication} composes them.
 *
 * @see <a href="https://github.com/Trilarion/freerails/blob/master/docs/design/architecture_client.md">Package responsibilities and contracts</a>
 */
package freerails.client;
