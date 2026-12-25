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
import freerails.client.format.MoneyFormatter;
import freerails.client.service.game.GameQueries;
import freerails.client.viewmodel.UiResults;
import freerails.client.viewmodel.report.ReportContent.NetWorth;
import freerails.client.viewmodel.report.ReportContent.Place;
import freerails.client.viewmodel.report.ReportContent.Ranking;
import freerails.client.format.RailroadLabel;
import freerails.model.finance.reporting.Leaderboard;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleObjectProperty;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/**
 * The reports tab: the reports on the player's railroad and the comparison of the railroads, of
 * which one is selected. Reports are only read while the tab is shown, because they are calculated
 * from all transactions. Confined to the user interface thread.
 */
public final class ReportViewModel {

    /** The most years the net worth graph shows: the last ones, up to the current year. */
    public static final int NET_WORTH_GRAPH_YEARS = 100;

    private final GameQueries queries;
    private final UiExecutor ui;
    private final Consumer<String> errors;
    private final ObjectProperty<Report> selected = new SimpleObjectProperty<>(this, "selected", Report.BALANCE_SHEET);
    private final ReadOnlyObjectWrapper<ReportContent> content = new ReadOnlyObjectWrapper<>(this, "content");
    private boolean shown;

    /**
     * Creates the view model.
     *
     * @param queries reads the reports
     * @param ui the user interface thread
     * @param errors shows an error to the player
     */
    public ReportViewModel(GameQueries queries, UiExecutor ui, Consumer<String> errors) {
        this.queries = Objects.requireNonNull(queries, "queries");
        this.ui = Objects.requireNonNull(ui, "ui");
        this.errors = Objects.requireNonNull(errors, "errors");
        selected.addListener((observable, oldValue, newValue) -> refresh());
    }

    /**
     * Returns the selected report.
     *
     * @return the property
     */
    public ObjectProperty<Report> selectedProperty() {
        return selected;
    }

    /**
     * Returns the content of the selected report.
     *
     * @return the property, {@code null} until a report is read
     */
    public ReadOnlyObjectProperty<ReportContent> contentProperty() {
        return content.getReadOnlyProperty();
    }

    /**
     * Sets whether the reports are shown, and reads the selected report once they are.
     *
     * @param shown whether the player sees the reports
     */
    public void setShown(boolean shown) {
        this.shown = shown;
        refresh();
    }

    /** Reads the selected report again if the reports are shown. */
    public void refresh() {
        if (!shown) {
            return;
        }
        Report report = selected.get();
        UiResults.handle(read(report), ui, result -> {
            // The player may have selected another report in the meantime.
            if (report == selected.get()) {
                content.set(result);
            }
        }, errors);
    }

    /**
     * Reads a report.
     *
     * @param report the report
     * @return its content
     */
    private CompletableFuture<ReportContent> read(Report report) {
        return switch (report) {
            case BALANCE_SHEET -> queries.balanceSheet().thenApply(Statements::of);
            case INCOME_STATEMENT -> queries.incomeStatement().thenApply(Statements::of);
            case LEADERBOARD -> queries.leaderboard().thenApply(ReportViewModel::ranking);
            case NET_WORTH -> queries.netWorthHistory(NET_WORTH_GRAPH_YEARS).thenApply(NetWorth::new);
        };
    }

    /**
     * Lays out the ranking of the railroads.
     *
     * @param entries the ranking
     * @return the ranking for display
     */
    private static Ranking ranking(List<Leaderboard.Entry> entries) {
        return new Ranking(entries.stream().map(entry -> new Place(
                RailroadLabel.of(entry.railroadName(), entry.player().getName()),
                MoneyFormatter.format(entry.netWorth()), Integer.toString(entry.stationCount()))).toList());
    }
}
