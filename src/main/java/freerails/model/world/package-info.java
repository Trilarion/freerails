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
 * Defines the central game-state API. {@link World} provides mutable access, while
 * {@link UnmodifiableWorld} is the query-oriented interface used by operations such
 * as move applicability checks. Despite its name, {@code UnmodifiableWorld}
 * includes a speed-setting method and is not a strictly read-only view.
 * {@link TerrainTile} is one cell of the map: its terrain type and optional track piece.
 *
 * @see <a href="https://github.com/Trilarion/freerails/blob/master/docs/development.md">Package responsibilities and contracts</a>
 */
package freerails.model.world;
