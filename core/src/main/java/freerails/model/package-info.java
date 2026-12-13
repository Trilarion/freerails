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
 * Root of the game domain. Its subpackages form three layers, and each package depends only
 * on packages in its own or a lower layer:
 * <ul>
 *     <li>Game elements, which do not read the world: {@code map}, {@code simulation},
 *     {@code player}, {@code economy}, {@code cargo}, {@code terrain}, {@code track},
 *     {@code train}, {@code station}, and {@code game}.</li>
 *     <li>The world, which holds all elements: {@code world}.</li>
 *     <li>Activities that read and change the world: {@code routing}, {@code construction},
 *     {@code operations}, {@code finance}, {@code city}, and {@code scenario}.</li>
 * </ul>
 * Not every model type has identical serialization, equality, or mutability guarantees.
 * Follow the contracts documented by the relevant type, and represent in-game changes
 * through game-action objects.
 *
 * @see <a href="https://github.com/Trilarion/freerails/blob/master/docs/design/architecture_core.md">Package responsibilities and contracts</a>
 */
package freerails.model;