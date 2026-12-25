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

import freerails.model.finance.reporting.NetWorthHistory;

import java.util.List;

/**
 * The data of the net worth graph.
 *
 * @param firstYear the first year of the graph
 * @param series each player's yearly net worth
 */
public record NetWorthGraph(int firstYear, List<NetWorthHistory.Series> series) {}
