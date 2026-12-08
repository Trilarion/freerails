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

package freerails.client.view.dialog;

import freerails.client.service.game.GameQueries.NetWorthGraph;
import freerails.client.viewmodel.UiResults;
import freerails.client.viewmodel.report.ReportViewModel;
import freerails.model.finance.reporting.NetWorthHistory;
import javafx.scene.Node;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.TextArea;
import javafx.scene.web.WebView;
import javafx.stage.Stage;

import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * The report dialogs: the balance sheet, the income statement, the leaderboard, and the net
 * worth graph. Each opens once its report is read.
 */
public final class ReportDialogs {

    private ReportDialogs() {
    }

    /**
     * Shows the player's balance sheet.
     *
     * @param owner the game window
     * @param reports the reports
     * @param errors shows an error to the player
     */
    public static void showBalanceSheet(Stage owner, ReportViewModel reports, Consumer<String> errors) {
        show(owner, "Balance Sheet", reports.balanceSheetHtml(), ReportDialogs::htmlView, errors);
    }

    /**
     * Shows the player's income statement.
     *
     * @param owner the game window
     * @param reports the reports
     * @param errors shows an error to the player
     */
    public static void showIncomeStatement(Stage owner, ReportViewModel reports, Consumer<String> errors) {
        show(owner, "Income Statement", reports.incomeStatementHtml(), ReportDialogs::htmlView, errors);
    }

    /**
     * Shows the railroads ranked by net worth.
     *
     * @param owner the game window
     * @param reports the reports
     * @param errors shows an error to the player
     */
    public static void showLeaderboard(Stage owner, ReportViewModel reports, Consumer<String> errors) {
        show(owner, "Leaderboard", reports.leaderboardText(), ReportDialogs::textView, errors);
    }

    /**
     * Shows each railroad's yearly net worth.
     *
     * @param owner the game window
     * @param reports the reports
     * @param errors shows an error to the player
     */
    public static void showNetWorthGraph(Stage owner, ReportViewModel reports, Consumer<String> errors) {
        show(owner, "Net Worth Graph", reports.netWorthGraph(), ReportDialogs::chart, errors);
    }

    /**
     * Shows a report once it is read.
     *
     * @param owner the game window
     * @param title the dialog's title
     * @param report the report
     * @param content creates the dialog's content
     * @param errors shows an error to the player
     * @param <T> the report type
     */
    private static <T> void show(Stage owner, String title, CompletableFuture<T> report, Function<T, Node> content,
                                 Consumer<String> errors) {
        report.thenAccept(value -> {
            Dialog<ButtonType> dialog = new Dialog<>();
            dialog.initOwner(owner);
            dialog.setTitle(title);
            dialog.getDialogPane().setContent(content.apply(value));
            dialog.getDialogPane().setPrefSize(620, 480);
            dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
            dialog.showAndWait();
        }).exceptionally(error -> {
            errors.accept(UiResults.message(error));
            return null;
        });
    }

    /**
     * Shows HTML.
     *
     * @param html the HTML
     * @return the view
     */
    private static Node htmlView(String html) {
        WebView view = new WebView();
        view.getEngine().loadContent(html);
        return view;
    }

    /**
     * Shows text.
     *
     * @param text the text
     * @return the text area
     */
    private static Node textView(String text) {
        TextArea area = new TextArea(text);
        area.setEditable(false);
        area.setWrapText(true);
        return area;
    }

    /**
     * Draws the net worth graph.
     *
     * @param graph the data
     * @return the chart
     */
    private static Node chart(NetWorthGraph graph) {
        int startYear = graph.startYear();
        NumberAxis xAxis = new NumberAxis(startYear, startYear + ReportViewModel.NET_WORTH_GRAPH_YEARS, 10);
        NumberAxis yAxis = new NumberAxis();
        xAxis.setLabel("Year");
        yAxis.setLabel("Net worth");
        LineChart<Number, Number> chart = new LineChart<>(xAxis, yAxis);
        chart.setTitle("Net Worth Graph");
        chart.setCreateSymbols(false);
        for (NetWorthHistory.Series playerHistory : graph.series()) {
            XYChart.Series<Number, Number> series = new XYChart.Series<>();
            series.setName(playerHistory.player().getName());
            for (NetWorthHistory.YearValue value : playerHistory.values()) {
                series.getData().add(new XYChart.Data<>(value.year(), value.value().amount()));
            }
            chart.getData().add(series);
        }
        return chart;
    }
}
