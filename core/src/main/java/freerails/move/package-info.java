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
 * Provides serializable actions that encapsulate changes to the game world.
 * Implementations follow the contract documented by {@link Move}. This package
 * defines what a move is, how moves are combined, and the {@link MoveGenerator}
 * interface. The simple moves, grouped by the state they change, and the move
 * generators are in subpackages, which may depend on this package but not the
 * other way round. How client and server exchange moves is not part of this
 * package.
 * <p>
 * Simple moves are the building blocks; complex effects combine them in a
 * {@link CompositeMove}, usually built by a move generator with
 * {@link CompositeMove#of}. A composite move checks every component against the
 * same original world and then applies the components in order, so a component
 * cannot rely on an earlier one to become applicable. Conditions on the whole
 * action, such as {@code RequireFundsMove}, are {@link CheckMove}s among the
 * components. Unless a move documents otherwise, it may be combined with moves
 * that affect independent state. Which moves may be combined is a semantic
 * contract for move generators; it cannot be inferred from move classes alone.
 * <p>
 * In particular, avoid combining track changes on the same or neighboring
 * tiles, a terrain change and a track change on the same tile, or updates to
 * the same field of the same train. Such moves overlap or depend on state
 * affected by the other move. Implement a dedicated move only for an action
 * whose parts would be invalid on their own.
 * The combination of an {@code AddTrainMove} and an
 * {@code AddTransactionMove} is an example of moves that affect independent
 * state. The track change, station removal, and schedule updates in
 * {@code DemolishStationMove} form one
 * coordinated station-removal action; that grouping should not be taken as
 * evidence that those moves are generally interchangeable or independently
 * reusable.
 *
 * @see <a href="https://github.com/Trilarion/freerails/blob/master/docs/design/architecture_core.md">Package responsibilities and contracts</a>
 */
package freerails.move;