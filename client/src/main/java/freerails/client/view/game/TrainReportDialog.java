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

import freerails.client.service.game.StationChoice;
import freerails.client.service.game.TrainConsist;
import freerails.client.view.dialog.Choices;
import freerails.client.viewmodel.game.ChoiceLabels;
import freerails.client.viewmodel.game.TrainReportViewModel;
import freerails.model.train.schedule.TrainOrder;
import javafx.beans.value.ChangeListener;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import org.kordamp.ikonli.materialdesign2.MaterialDesignA;
import org.kordamp.ikonli.materialdesign2.MaterialDesignC;
import org.kordamp.ikonli.materialdesign2.MaterialDesignF;

import java.util.List;
import java.util.Optional;

/**
 * The train report: the train's engine and wagons as a picture, the cargo on board, and the
 * schedule with an arrow at the next stop. Buttons edit the stops and their consists, step to
 * the last and next train, open the train list, and close the report.
 */
final class TrainReportDialog {

    /** The height of the train picture in pixels. */
    private static final double PICTURE_HEIGHT = 48;
    /** The size of the arrow at the next stop. */
    private static final int ARROW_SIZE = 16;

    private TrainReportDialog() {
    }

    /**
     * Shows the report and returns when it is closed.
     *
     * @param owner the owner window
     * @param viewModel the report
     * @param consists draws the train
     * @param showTrainList opens the train list, after the report is closed with its button
     */
    static void show(Stage owner, TrainReportViewModel viewModel, ConsistView consists, Runnable showTrainList) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.initOwner(owner);
        dialog.setTitle("Train Report");

        ScrollPane picture = new ScrollPane();
        picture.setFitToHeight(true);
        picture.setPrefViewportHeight(PICTURE_HEIGHT + 4);
        picture.setStyle("-fx-background-color: transparent;");
        Label cargo = new Label();
        cargo.textProperty().bind(viewModel.cargoSummaryProperty());
        ChangeListener<TrainConsist> consistListener = (observable, oldValue, newValue) -> {
            if (newValue != null && !newValue.equals(oldValue)) {
                picture.setContent(consists.picture(newValue, PICTURE_HEIGHT));
                dialog.setHeaderText("Train " + newValue.trainId() + " – " + newValue.engineName());
            }
        };
        viewModel.consistProperty().addListener(consistListener);
        dialog.setHeaderText("Train " + viewModel.trainId());

        ListView<TrainOrder> orders = new ListView<>(viewModel.orders());
        orders.setPrefSize(460, 220);
        orders.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(TrainOrder order, boolean empty) {
                super.updateItem(order, empty);
                if (empty || order == null) {
                    setText(null);
                    setGraphic(null);
                    return;
                }
                setText(viewModel.describe(order));
                setGraphic(getIndex() == viewModel.nextStopIndexProperty().get() ? arrow() : spacer());
            }
        });
        ChangeListener<Number> nextStop = (observable, oldValue, newValue) -> orders.refresh();
        viewModel.nextStopIndexProperty().addListener(nextStop);
        ChangeListener<Number> fromViewModel = (observable, oldValue, newValue) ->
                orders.getSelectionModel().select(newValue.intValue());
        viewModel.selectedIndexProperty().addListener(fromViewModel);
        orders.getSelectionModel().selectedIndexProperty().addListener(
                (observable, oldValue, newValue) -> viewModel.selectedIndexProperty().set(newValue.intValue()));

        VBox actions = new VBox(6,
                new Label("Stops"),
                button("Add stop", () -> viewModel.chooseStation(
                        stations -> chooseStation(owner, stations).ifPresent(station -> viewModel.addStop(station, false)))),
                button("Urgent stop", () -> viewModel.chooseStation(
                        stations -> chooseStation(owner, stations).ifPresent(station -> viewModel.addStop(station, true)))),
                button("Go to now", viewModel::goTo),
                button("Change station", () -> viewModel.chooseStationForSelected(
                        stations -> chooseStation(owner, stations).ifPresent(viewModel::changeStation))),
                button("Remove stop", viewModel::removeStop),
                button("Move up", viewModel::moveUp),
                button("Move down", viewModel::moveDown),
                new Separator(),
                new Label("Consist"),
                button("Keep consist", viewModel::keepConsist),
                button("Auto consist", viewModel::autoConsist),
                button("Toggle wait until full", viewModel::toggleWait),
                button("Add wagon", () -> viewModel.chooseWagon(cargos -> Choices
                        .choose(owner, "Add Wagon", "Choose a wagon type", null, cargos, ChoiceLabels::of)
                        .ifPresent(viewModel::addWagon))),
                button("Remove last wagon", viewModel::removeLastWagon));
        ScrollPane actionPane = new ScrollPane(actions);
        actionPane.setFitToWidth(true);
        actionPane.setPrefWidth(185);

        boolean[] openTrainList = {false};
        Button last = button("Last", viewModel::last);
        last.setGraphic(Icons.icon(MaterialDesignC.CHEVRON_LEFT, Icons.TAB_SIZE));
        Button next = button("Next", viewModel::next);
        next.setGraphic(Icons.icon(MaterialDesignC.CHEVRON_RIGHT, Icons.TAB_SIZE));
        Button trainList = button("Train list", () -> {
            openTrainList[0] = true;
            dialog.setResult(ButtonType.CLOSE);
            dialog.close();
        });
        trainList.setGraphic(Icons.icon(MaterialDesignF.FORMAT_LIST_BULLETED, Icons.TAB_SIZE));
        HBox stepping = new HBox(6, last, next, trainList);
        stepping.setAlignment(Pos.CENTER_LEFT);

        HBox schedule = new HBox(10, orders, actionPane);
        HBox.setHgrow(orders, Priority.ALWAYS);
        VBox content = new VBox(8, picture, cargo, schedule, stepping);
        VBox.setVgrow(schedule, Priority.ALWAYS);
        dialog.getDialogPane().setContent(content);
        dialog.getDialogPane().setPrefSize(760, 520);
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        viewModel.refresh();
        dialog.showAndWait();
        viewModel.selectedIndexProperty().removeListener(fromViewModel);
        viewModel.nextStopIndexProperty().removeListener(nextStop);
        viewModel.consistProperty().removeListener(consistListener);
        if (openTrainList[0]) {
            showTrainList.run();
        }
    }

    /**
     * Returns the arrow at the stop the train heads for.
     *
     * @return the arrow
     */
    private static javafx.scene.Node arrow() {
        return Icons.icon(MaterialDesignA.ARROW_RIGHT_BOLD, ARROW_SIZE);
    }

    /**
     * Returns an empty space as wide as the arrow, so that the stops line up.
     *
     * @return the space
     */
    private static Region spacer() {
        Region space = new Region();
        space.setMinWidth(ARROW_SIZE);
        space.setPrefWidth(ARROW_SIZE);
        return space;
    }

    /**
     * Creates a full-width button.
     *
     * @param text the text
     * @param action what the button does
     * @return the button
     */
    private static Button button(String text, Runnable action) {
        Button button = new Button(text);
        button.setMaxWidth(Double.MAX_VALUE);
        button.setOnAction(event -> action.run());
        return button;
    }

    /**
     * Lets the player choose a station.
     *
     * @param owner the owner window
     * @param stations the player's stations
     * @return the chosen station, or empty if the choice was cancelled
     */
    private static Optional<StationChoice> chooseStation(Stage owner, List<StationChoice> stations) {
        return Choices.choose(owner, "Select Station", "Choose a station", null, stations, ChoiceLabels::of);
    }
}
