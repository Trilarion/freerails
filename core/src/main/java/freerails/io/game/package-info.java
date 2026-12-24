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
 * The file format of saved games, which is the scenario format with files for the state of the game
 * added. {@link freerails.io.game.FileGameStore} supplies the server with the bundled scenarios
 * and the game files of a folder; {@code GameArchive} reads and writes a game file, a zip file;
 * {@code StateFiles} defines the content of the state files; and {@code WorldState} converts
 * between them and the world. The versioning and the {@code GameFormatTest} workflow are described
 * in {@code docs/design/architecture_core.md} under "Savegame compatibility".
 *
 * @see <a href="https://github.com/Trilarion/freerails/blob/master/docs/design/architecture_core.md">Package responsibilities and contracts</a>
 */
package freerails.io.game;
