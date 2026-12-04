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
 * Creates moves from user requests and current world state. Generated actions
 * follow the contract of {@link freerails.move.Move}.
 * <p>
 * The {@link freerails.move.MoveGenerator}s are sent by clients and run on the
 * client and the server. The server creates its own moves with
 * {@link freerails.move.generator.AdvanceTrainMoves},
 * {@link freerails.move.generator.BuildTrainMoves}, and
 * {@link freerails.move.generator.CityGrowthMoves}. {@link freerails.move.generator.TrackMoves}
 * is the public helper for track moves; the other helpers, such as the track charges, the
 * cargo transfer, and the train stops, are package-private.
 *
 * @see <a href="https://github.com/Trilarion/freerails/blob/master/docs/development.md">Package responsibilities and contracts</a>
 */
package freerails.move.generator;
