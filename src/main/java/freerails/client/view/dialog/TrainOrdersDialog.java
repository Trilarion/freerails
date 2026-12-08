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

import freerails.client.viewmodel.UiResults;
import freerails.client.viewmodel.game.TrainOrdersViewModel;
import freerails.model.train.schedule.TrainOrder;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.beans.value.ChangeListener;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.util.function.Consumer;

/**
 * The dialog that shows and edits a train's schedule. It reads the schedule every 250 ms.
 */
public final class TrainOrdersDialog {

    private TrainOrdersDialog() {
    }

    /**
     * Shows the schedule of a train.
     *
     * @param owner the game window
     * @param viewModel the train's schedule
     * @param errors shows an error to the player
     */
    public static void show(Stage owner, TrainOrdersViewModel viewModel, Consumer<String> errors) {
        ListView<TrainOrder> orders = new ListView<>(viewModel.orders());
        orders.setPrefSize(460, 240);
        orders.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(TrainOrder order, boolean empty) {
                super.updateItem(order, empty);
                setText(empty || order == null ? null : viewModel.describe(order));
            }
        });
        ChangeListener<Number> fromViewModel = (observable, oldValue, newValue) ->
                orders.getSelectionModel().select(newValue.intValue());
        viewModel.selectedIndexProperty().addListener(fromViewModel);
        orders.getSelectionModel().selectedIndexProperty().addListener(
                (observable, oldValue, newValue) -> viewModel.selectedIndexProperty().set(newValue.intValue()));

        Button addStop = button("Add stop", () -> chooseStation(owner, viewModel, errors,
                station -> viewModel.addStop(station, false)));
        Button urgentStop = button("Urgent stop", () -> chooseStation(owner, viewModel, errors,
                station -> viewModel.addStop(station, true)));
        Button goTo = button("Go to now", viewModel::goTo);
        Button changeStation = button("Change station", () -> {
            if (viewModel.requireSelection()) {
                chooseStation(owner, viewModel, errors, viewModel::changeStation);
            }
        });
        Button removeStop = button("Remove stop", viewModel::removeStop);
        Button moveUp = button("Move up", viewModel::moveUp);
        Button moveDown = button("Move down", viewModel::moveDown);
        Button keepConsist = button("Keep consist", viewModel::keepConsist);
        Button autoConsist = button("Auto consist", viewModel::autoConsist);
        Button toggleWait = button("Toggle wait until full", viewModel::toggleWait);
        Button addWagon = button("Add wagon", () -> {
            if (viewModel.requireSelection()) {
                chooseWagon(owner, viewModel, errors);
            }
        });
        Button removeWagon = button("Remove last wagon", viewModel::removeLastWagon);
        VBox actions = new VBox(6, addStop, urgentStop, goTo, changeStation, removeStop,
                moveUp, moveDown, keepConsist, autoConsist, toggleWait, addWagon, removeWagon);
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.initOwner(owner);
        dialog.setTitle("Train Orders");
        dialog.setHeaderText("Train " + viewModel.trainId() + " schedule");
        ScrollPane actionPane = new ScrollPane(actions);
        actionPane.setFitToWidth(true);
        actionPane.setPrefWidth(175);
        dialog.getDialogPane().setContent(new HBox(10, orders, actionPane));
        dialog.getDialogPane().setPrefSize(760, 420);
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        Timeline refresh = new Timeline(new KeyFrame(Duration.millis(250), event -> viewModel.refresh()));
        refresh.setCycleCount(Timeline.INDEFINITE);
        dialog.setOnShown(event -> refresh.play());
        dialog.setOnHidden(event -> refresh.stop());
        viewModel.refresh();
        dialog.showAndWait();
        refresh.stop();
        viewModel.selectedIndexProperty().removeListener(fromViewModel);
    }

    /**
     * Creates a button.
     *
     * @param text the text
     * @param action what it does
     * @return the button
     */
    private static Button button(String text, Runnable action) {
        Button button = new Button(text);
        button.setOnAction(event -> action.run());
        return button;
    }

    /**
     * Lets the player choose one of their stations.
     *
     * @param owner the game window
     * @param viewModel the train's schedule
     * @param errors shows an error to the player
     * @param chosen receives the chosen station
     */
    private static void chooseStation(Stage owner, TrainOrdersViewModel viewModel, Consumer<String> errors,
                                      Consumer<freerails.client.service.game.GameQueries.StationChoice> chosen) {
        viewModel.stationChoices().thenAccept(stations -> {
            if (stations.isEmpty()) {
                errors.accept("Build a station before editing a train schedule.");
                return;
            }
            Choices.choose(owner, "Select Station", "Choose a station", null, stations, station -> station.label())
                    .ifPresent(chosen);
        }).exceptionally(error -> {
            errors.accept(UiResults.message(error));
            return null;
        });
    }

    /**
     * Lets the player choose a wagon to add to the selected stop.
     *
     * @param owner the game window
     * @param viewModel the train's schedule
     * @param errors shows an error to the player
     */
    private static void chooseWagon(Stage owner, TrainOrdersViewModel viewModel, Consumer<String> errors) {
        viewModel.cargoChoices().thenAccept(cargos -> {
            if (cargos.isEmpty()) {
                errors.accept("This game has no wagon types.");
                return;
            }
            Choices.choose(owner, "Add Wagon", "Choose a wagon type", null, cargos, cargo -> cargo.label())
                    .ifPresent(viewModel::addWagon);
        }).exceptionally(error -> {
            errors.accept(UiResults.message(error));
            return null;
        });
    }
}
