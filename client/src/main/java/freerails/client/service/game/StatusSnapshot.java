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

package freerails.client.service.game;

import freerails.model.economy.Money;
import freerails.model.simulation.Clock;
import freerails.model.simulation.Speed;
import freerails.model.simulation.Time;

/**
 * The name of the player's railroad, the date, the player's cash, the game speed, and whether the player is the host.
 *
 * @param railroadName the name of the player's railroad
 * @param clock the game's clock, whose start year and year length are used
 * @param time the time of the snapshot
 * @param cash the player's cash
 * @param speed the game speed
 * @param host whether the player is the host
 */
public record StatusSnapshot(String railroadName, Clock clock, Time time, Money cash, Speed speed,
                             boolean host) {}
