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

package freerails.client.view.game;

import freerails.client.i18n.Messages;
import freerails.client.viewmodel.report.Report;
import freerails.client.viewmodel.report.ReportContent;
import freerails.client.viewmodel.report.ReportViewModel;
import freerails.model.finance.reporting.NetWorthHistory;
import javafx.beans.value.ChangeListener;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

/**
 * The reports tab: the buttons that select a report, and the selected report below them. It binds
 * to the {@link ReportViewModel} of the current game and keeps the selected report in a new game.
 */
final class ReportsPanel {

    private static final double MIN_CHART_HEIGHT = 240;

    private final ToggleGroup reports = new ToggleGroup();
    private final VBox report = new VBox();
    private final VBox content;
    private final ChangeListener<ReportContent> contentListener =
            (observable, oldValue, newValue) -> showReport(newValue);
    private ReportViewModel viewModel;

    /** Creates the reports tab. */
    ReportsPanel() {
        HBox buttons = new HBox(4);
        for (Report each : Report.values()) {
            ToggleButton button = new ToggleButton(each.title());
            button.setUserData(each);
            button.setToggleGroup(reports);
            buttons.getChildren().add(button);
        }
        reports.selectToggle(reports.getToggles().getFirst());
        reports.selectedToggleProperty().addListener((observable, oldValue, newValue) -> {
            if (newValue == null) {
                // One report is always selected.
                reports.selectToggle(oldValue);
            } else if (viewModel != null) {
                viewModel.selectedProperty().set(selected());
            }
        });
        report.setPadding(new Insets(0, 8, 0, 0));
        ScrollPane scroll = new ScrollPane(report);
        scroll.setFitToWidth(true);
        // Lets the graph fill the tab.
        scroll.setFitToHeight(true);
        scroll.setStyle("-fx-background-color: transparent;");
        VBox.setVgrow(scroll, Priority.ALWAYS);
        content = new VBox(8, buttons, scroll);
        content.setPadding(new Insets(8));
    }

    /**
     * Returns the content of the tab.
     *
     * @return the content
     */
    Node content() {
        return content;
    }

    /**
     * Binds the tab to the reports of a new game.
     *
     * @param newViewModel the reports
     */
    void bind(ReportViewModel newViewModel) {
        unbind();
        viewModel = newViewModel;
        viewModel.selectedProperty().set(selected());
        viewModel.contentProperty().addListener(contentListener);
        showReport(viewModel.contentProperty().get());
    }

    /** Empties the tab when there is no game to show. */
    void unbind() {
        if (viewModel != null) {
            viewModel.contentProperty().removeListener(contentListener);
            viewModel = null;
        }
        report.getChildren().clear();
    }

    private Report selected() {
        return (Report) reports.getSelectedToggle().getUserData();
    }

    /**
     * Shows a report.
     *
     * @param value the report, or {@code null} if none is read yet
     */
    private void showReport(ReportContent value) {
        if (value == null) {
            report.getChildren().clear();
            return;
        }
        Node node = switch (value) {
            case ReportContent.Statement statement -> statement(statement);
            case ReportContent.Ranking ranking -> ranking(ranking);
            case ReportContent.NetWorth netWorth -> chart(netWorth);
        };
        VBox.setVgrow(node, Priority.ALWAYS);
        report.getChildren().setAll(node);
    }

    /**
     * Creates the table of a statement.
     *
     * @param statement the statement
     * @return the table
     */
    private static Node statement(ReportContent.Statement statement) {
        GridPane table = FigureTable.create(2);
        FigureTable.addRow(table, true, statement.title(), statement.firstPeriod(), statement.secondPeriod());
        for (ReportContent.Line line : statement.lines()) {
            FigureTable.addRow(table, line.emphasized(), line.label(), line.first(), line.second());
        }
        return table;
    }

    /**
     * Creates the table of a ranking.
     *
     * @param ranking the ranking
     * @return the table
     */
    private static Node ranking(ReportContent.Ranking ranking) {
        GridPane table = FigureTable.create(2);
        FigureTable.addRow(table, true, Messages.text("report.railroad"), Messages.text("report.net_worth"),
                Messages.text("report.stations"));
        int rank = 1;
        for (ReportContent.Place place : ranking.places()) {
            FigureTable.addRow(table, false, rank++ + ". " + place.railroad(), place.netWorth(), place.stations());
        }
        return table;
    }

    /**
     * Draws the net worth graph.
     *
     * @param netWorth the data
     * @return the chart
     */
    private static Node chart(ReportContent.NetWorth netWorth) {
        int firstYear = netWorth.graph().firstYear();
        NumberAxis xAxis = new NumberAxis(firstYear, firstYear + ReportViewModel.NET_WORTH_GRAPH_YEARS, 10);
        // The default format groups the digits of the years.
        xAxis.setTickLabelFormatter(new StringConverter<>() {
            @Override
            public String toString(Number year) {
                return Integer.toString(year.intValue());
            }

            @Override
            public Number fromString(String text) {
                return Integer.valueOf(text);
            }
        });
        NumberAxis yAxis = new NumberAxis();
        xAxis.setLabel(Messages.text("report.year"));
        yAxis.setLabel(Messages.text("report.net_worth"));
        LineChart<Number, Number> chart = new LineChart<>(xAxis, yAxis);
        // The graph is drawn again whenever it changes, and must not start over each time.
        chart.setAnimated(false);
        // In the first year there is no line yet, only a point.
        chart.setCreateSymbols(netWorth.graph().series().stream().allMatch(series -> series.values().size() < 2));
        chart.setMinHeight(MIN_CHART_HEIGHT);
        for (NetWorthHistory.Series playerHistory : netWorth.graph().series()) {
            XYChart.Series<Number, Number> series = new XYChart.Series<>();
            series.setName(netWorth.label(playerHistory));
            for (NetWorthHistory.YearValue value : playerHistory.values()) {
                series.getData().add(new XYChart.Data<>(value.year(), value.value().amount()));
            }
            chart.getData().add(series);
        }
        return chart;
    }
}
