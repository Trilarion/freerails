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
 * Defines the game world, which holds all game elements. {@link World} provides mutable
 * access, while {@link UnmodifiableWorld} is the query-oriented interface used, for example,
 * by move applicability checks. Despite its name, {@code UnmodifiableWorld} includes a
 * speed-setting method and is not a strictly read-only view. {@link ProposedTrackWorld} is a
 * read-only view with proposed track changes on top, used to preview track building.
 * {@link TerrainTile} is one cell of the map: its terrain type and optional track piece.
 *
 * @see <a href="https://github.com/Trilarion/freerails/blob/master/docs/design/architecture_core.md">Package responsibilities and contracts</a>
 */
package freerails.model.world;
