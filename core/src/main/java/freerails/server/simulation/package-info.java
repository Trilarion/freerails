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
 * Advances a running game in real time ({@link freerails.server.simulation.GameSimulation}): decides
 * which of the server's own moves are due and hands them to the server, which owns the world and
 * applies them. Messages for single players go out through a
 * {@link freerails.server.simulation.PlayerMessageReceiver}. This package knows nothing about
 * connections or storage; it may depend only on {@code model}, {@code move}, and {@code util}.
 *
 * @see <a href="https://github.com/Trilarion/freerails/blob/master/docs/design/architecture_core.md">Package responsibilities and contracts</a>
 */
package freerails.server.simulation;
