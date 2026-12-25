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

package freerails.client.viewmodel.report;

import freerails.client.format.RailroadLabel;
import freerails.model.finance.reporting.NetWorthHistory;
import freerails.client.service.game.NetWorthGraph;

import java.util.List;

/**
 * What the reports tab shows. The texts are ready for display, and equal contents look the same.
 */
public sealed interface ReportContent {

    /**
     * A financial statement with the figures of two periods.
     *
     * @param title the title with the year
     * @param firstPeriod the heading of the first figures
     * @param secondPeriod the heading of the second figures
     * @param lines the lines
     */
    record Statement(String title, String firstPeriod, String secondPeriod, List<Line> lines)
            implements ReportContent {
    }

    /**
     * A line of a statement.
     *
     * @param label what the figures are
     * @param first the figure of the first period, empty for a heading
     * @param second the figure of the second period, empty for a heading
     * @param emphasized whether the line is a heading or a result
     */
    record Line(String label, String first, String second, boolean emphasized) {
    }

    /**
     * The railroads ranked by net worth.
     *
     * @param places the railroads, richest first
     */
    record Ranking(List<Place> places) implements ReportContent {
    }

    /**
     * A railroad of the ranking.
     *
     * @param railroad the name of the railroad with that of its player
     * @param netWorth the net worth
     * @param stations the number of stations
     */
    record Place(String railroad, String netWorth, String stations) {
    }

    /**
     * The yearly net worth of the railroads.
     *
     * @param graph the data
     */
    record NetWorth(NetWorthGraph graph) implements ReportContent {

        /**
         * Returns the label of a railroad's line in the graph.
         *
         * @param series the railroad's figures
         * @return the name of the railroad with that of its player
         */
        public String label(NetWorthHistory.Series series) {
            return RailroadLabel.of(series.railroadName(), series.player().getName());
        }
    }
}
