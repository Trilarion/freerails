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

import freerails.client.concurrent.UiExecutor;
import freerails.client.service.game.GameQueries;
import freerails.client.service.game.GameQueries.NetWorthGraph;
import freerails.client.viewmodel.UiResults;
import freerails.client.viewmodel.format.MoneyFormatter;
import freerails.model.finance.reporting.Leaderboard;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;

/**
 * The reports on the player's railroad and the ranking of the railroads. Each report is read when
 * it is asked for.
 */
public final class ReportViewModel {

    /** The most years the net worth graph shows. */
    public static final int NET_WORTH_GRAPH_YEARS = 100;

    private final GameQueries queries;
    private final UiExecutor ui;

    /**
     * Creates the view model.
     *
     * @param queries reads the reports
     * @param ui the user interface thread
     */
    public ReportViewModel(GameQueries queries, UiExecutor ui) {
        this.queries = Objects.requireNonNull(queries, "queries");
        this.ui = Objects.requireNonNull(ui, "ui");
    }

    /**
     * Returns the player's balance sheet.
     *
     * @return the HTML, on the user interface thread
     */
    public CompletableFuture<String> balanceSheetHtml() {
        return UiResults.onUi(queries.balanceSheet().thenApply(BalanceSheetTemplate::html), ui);
    }

    /**
     * Returns the player's income statement.
     *
     * @return the HTML, on the user interface thread
     */
    public CompletableFuture<String> incomeStatementHtml() {
        return UiResults.onUi(queries.incomeStatement().thenApply(IncomeStatementTemplate::html), ui);
    }

    /**
     * Returns the railroads ranked by net worth, one line each.
     *
     * @return the text, on the user interface thread
     */
    public CompletableFuture<String> leaderboardText() {
        return UiResults.onUi(queries.leaderboard().thenApply(ReportViewModel::leaderboardText), ui);
    }

    /**
     * Describes the ranking of the railroads.
     *
     * @param entries the ranking
     * @return one line per railroad
     */
    static String leaderboardText(List<Leaderboard.Entry> entries) {
        StringBuilder report = new StringBuilder();
        for (Leaderboard.Entry entry : entries) {
            report.append(entry.player().getName()).append(" — ")
                    .append(MoneyFormatter.format(entry.netWorth()))
                    .append(" net worth, ")
                    .append(entry.stationCount()).append(" stations\n");
        }
        return report.toString();
    }

    /**
     * Returns each railroad's yearly net worth.
     *
     * @return the history, on the user interface thread
     */
    public CompletableFuture<NetWorthGraph> netWorthGraph() {
        return UiResults.onUi(queries.netWorthHistory(NET_WORTH_GRAPH_YEARS), ui);
    }
}
