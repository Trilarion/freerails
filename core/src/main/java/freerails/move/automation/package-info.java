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
 * Creates the moves that only the server makes as the game runs: building ordered trains
 * ({@link freerails.move.automation.TrainProduction}, {@link freerails.move.automation.BuildTrainMoves}),
 * moving trains and handling their stops ({@link freerails.move.automation.TrainDispatch},
 * {@link freerails.move.automation.AdvanceTrainMoves}), and the changes at the end of each month
 * ({@link freerails.move.automation.MonthEndMoves}) and year
 * ({@link freerails.move.automation.YearEndMoves}, {@link freerails.move.automation.CityGrowthMoves}).
 * <p>
 * None of these are move generators, and clients may not send the moves they create. They only
 * build moves from the world and hand them to a {@link freerails.move.MoveReceiver}; when they run
 * is decided by the server's simulation. The helpers for train stops and cargo transfer are
 * package-private.
 *
 * @see <a href="https://github.com/Trilarion/freerails/blob/master/docs/design/architecture_core.md">Package responsibilities and contracts</a>
 */
package freerails.move.automation;
