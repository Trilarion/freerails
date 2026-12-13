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
 * Provides the client's threading interfaces: {@link freerails.client.concurrent.UiExecutor} for
 * the user interface thread and {@link freerails.client.concurrent.GameExecutor} for the work on
 * the game, and the thread a game runs on with the loop that updates it. This package uses no
 * other client package.
 *
 * @see <a href="https://github.com/Trilarion/freerails/blob/master/docs/design/architecture_client.md">Package responsibilities and contracts</a>
 */
package freerails.client.concurrent;
