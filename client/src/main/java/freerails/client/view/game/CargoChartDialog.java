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
import freerails.client.viewmodel.game.CargoChartViewModel;
import freerails.client.viewmodel.game.CargoChartViewModel.CargoBlock;
import freerails.client.viewmodel.game.CargoChartViewModel.DemandRow;
import freerails.client.viewmodel.game.CargoChartViewModel.SourceRow;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.VPos;
import javafx.print.PageLayout;
import javafx.print.PageOrientation;
import javafx.print.Printer;
import javafx.print.PrinterJob;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.transform.Scale;
import javafx.stage.Stage;

import java.util.List;

/**
 * The cargo chart: for each cargo type its sources on the left and its demands on the right. It
 * can be printed on one page.
 */
final class CargoChartDialog {

    /** The height of a wagon picture in pixels. */
    private static final double WAGON_HEIGHT = 16;
    private static final int COLUMNS = 7;
    private static final int CARGO_COLUMN = 3;

    private CargoChartDialog() {
    }

    /**
     * Reads the chart and shows it.
     *
     * @param owner the owner window
     * @param viewModel the chart
     * @param consists draws the wagons
     */
    static void show(Stage owner, CargoChartViewModel viewModel, ConsistView consists) {
        viewModel.open(cargos -> {
            Dialog<ButtonType> dialog = create(cargos, consists);
            dialog.initOwner(owner);
            dialog.showAndWait();
        });
    }

    /**
     * Creates the dialog.
     *
     * @param cargos the cargo types
     * @param consists draws the wagons
     * @return the dialog
     */
    static Dialog<ButtonType> create(List<CargoBlock> cargos, ConsistView consists) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle(Messages.text("cargo_chart.title"));
        dialog.setHeaderText(Messages.text("cargo_chart.header"));
        dialog.setResizable(true);
        ScrollPane scrollPane = new ScrollPane(chart(cargos, consists));
        scrollPane.setFitToWidth(true);
        scrollPane.setPrefViewportHeight(560);
        // Only a permanent scroll bar is counted in the width, so that the chart fits beside it.
        scrollPane.setVbarPolicy(ScrollPane.ScrollBarPolicy.ALWAYS);
        VBox.setVgrow(scrollPane, Priority.ALWAYS);
        Label problem = new Label();
        problem.managedProperty().bind(problem.textProperty().isNotEmpty());
        dialog.getDialogPane().setContent(new VBox(6, scrollPane, problem));

        ButtonType print = new ButtonType(Messages.text("cargo_chart.print"), ButtonBar.ButtonData.LEFT);
        dialog.getDialogPane().getButtonTypes().setAll(print, ButtonType.CLOSE);
        dialog.getDialogPane().lookupButton(print).addEventFilter(ActionEvent.ACTION, event -> {
            // The chart stays open.
            event.consume();
            problem.setText(print(dialog, chart(cargos, consists)));
        });
        // Otherwise the first button has the focus, and Enter would print.
        dialog.setOnShown(event -> dialog.getDialogPane().lookupButton(ButtonType.CLOSE).requestFocus());
        return dialog;
    }

    /**
     * Lets the player choose a printer and prints the chart.
     *
     * @param dialog the owner of the print dialog
     * @param chart the chart, which is not shown elsewhere
     * @return what went wrong, or an empty text
     */
    private static String print(Dialog<?> dialog, Region chart) {
        PrinterJob job = PrinterJob.createPrinterJob();
        if (job == null) {
            return Messages.text("cargo_chart.no_printer");
        }
        Printer printer = job.getPrinter();
        job.getJobSettings().setJobName(Messages.text("cargo_chart.print_job"));
        job.getJobSettings().setPageLayout(printer.createPageLayout(printer.getDefaultPageLayout().getPaper(),
                PageOrientation.LANDSCAPE, Printer.MarginType.DEFAULT));
        if (!job.showPrintDialog(dialog.getDialogPane().getScene().getWindow())) {
            job.cancelJob();
            return "";
        }
        // The player may have chosen another printer or paper.
        PageLayout layout = job.getJobSettings().getPageLayout();
        Node page = page(chart, layout.getPrintableWidth(), layout.getPrintableHeight());
        if (job.printPage(layout, page) && job.endJob()) {
            return "";
        }
        job.cancelJob();
        return Messages.text("cargo_chart.print_failed");
    }

    /**
     * Scales the chart down so that it fits on a page.
     *
     * @param chart the chart
     * @param width the printable width of the page
     * @param height the printable height of the page
     * @return the content of the page
     */
    static Node page(Region chart, double width, double height) {
        Group page = new Group(chart);
        // Only a scene gives the chart its styles and its size.
        new Scene(page);
        page.applyCss();
        page.layout();
        double scale = Math.min(1, Math.min(width / chart.getWidth(), height / chart.getHeight()));
        chart.getTransforms().setAll(new Scale(scale, scale));
        return page;
    }

    /**
     * Lays out the chart, black on white for the printer.
     *
     * @param cargos the cargo types
     * @param consists draws the wagons
     * @return the chart
     */
    static Region chart(List<CargoBlock> cargos, ConsistView consists) {
        GridPane grid = new GridPane(16, 2);
        grid.setPadding(new Insets(8));
        grid.setStyle("-fx-background-color: white;");
        String[] titles = {Messages.text("cargo_chart.raw_materials"), Messages.text("cargo_chart.supplied_by"),
                Messages.text("cargo_chart.rate"), Messages.text("cargo_chart.cargo"),
                Messages.text("cargo_chart.demanded_by"), Messages.text("cargo_chart.tiles"),
                Messages.text("cargo_chart.products")};
        for (int column = 0; column < COLUMNS; column++) {
            grid.add(label(titles[column], true), column, 0);
        }
        int row = 1;
        for (CargoBlock cargo : cargos) {
            grid.add(new Separator(), 0, row++, COLUMNS, 1);
            int rows = Math.max(cargo.sources().size(), cargo.demands().size());
            for (int i = 0; i < cargo.sources().size(); i++) {
                SourceRow source = cargo.sources().get(i);
                grid.add(label(source.rawMaterials(), false), 0, row + i);
                grid.add(label(source.place(), false), 1, row + i);
                grid.add(label(source.rate(), false), 2, row + i);
            }
            VBox name = new VBox(consists.equalWagons(cargo.cargoId(), 1, WAGON_HEIGHT), label(cargo.name(), true));
            name.setAlignment(Pos.TOP_LEFT);
            grid.add(name, CARGO_COLUMN, row, 1, rows);
            for (int i = 0; i < cargo.demands().size(); i++) {
                DemandRow demand = cargo.demands().get(i);
                grid.add(label(demand.place(), false), CARGO_COLUMN + 1, row + i);
                grid.add(label(demand.tiles(), false), CARGO_COLUMN + 2, row + i);
                grid.add(label(demand.products(), false), CARGO_COLUMN + 3, row + i);
            }
            row += rows;
        }
        return grid;
    }

    /**
     * Creates a text of the chart that is never cut off.
     *
     * @param text the text
     * @param bold whether it is bold
     * @return the label
     */
    private static Label label(String text, boolean bold) {
        Label label = new Label(text);
        label.setMinWidth(Region.USE_PREF_SIZE);
        GridPane.setValignment(label, VPos.TOP);
        label.setStyle("-fx-text-fill: black;" + (bold ? " -fx-font-weight: bold;" : ""));
        return label;
    }
}
