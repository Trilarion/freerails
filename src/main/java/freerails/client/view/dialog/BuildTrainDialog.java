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

import freerails.client.service.game.GameQueries.Choice;
import freerails.client.viewmodel.UiResults;
import freerails.client.viewmodel.game.BuildTrainViewModel;
import javafx.collections.FXCollections;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.function.Consumer;

/**
 * The dialogs that build a train: the engine shop, the engine, and then the wagons. They open
 * once the options are read.
 */
public final class BuildTrainDialog {

    private BuildTrainDialog() {
    }

    /**
     * Lets the player build a train.
     *
     * @param owner the game window
     * @param viewModel the train to build
     * @param errors shows an error to the player
     */
    public static void show(Stage owner, BuildTrainViewModel viewModel, Consumer<String> errors) {
        viewModel.options().thenAccept(options -> {
            if (options.shops().isEmpty()) {
                errors.accept("Build an engine shop at a station before building trains.");
                return;
            }
            if (options.engines().isEmpty() || options.cargos().isEmpty()) {
                errors.accept("This game has no available engine or wagon types.");
                return;
            }
            Choices.choose(owner, "Build Train", "Choose an engine shop", null, options.shops(), Choice::label)
                    .ifPresent(shop -> Choices.choose(owner, "Build Train", "Choose an engine", null,
                            options.engines(), Choice::label)
                            .ifPresent(engine -> {
                                if (chooseWagons(owner, viewModel, options.cargos())) {
                                    viewModel.order(shop, engine);
                                }
                            }));
        }).exceptionally(error -> {
            errors.accept(UiResults.message(error));
            return null;
        });
    }

    /**
     * Lets the player add and remove wagons.
     *
     * @param owner the game window
     * @param viewModel the train to build
     * @param cargos the wagon types
     * @return whether the player queued the train
     */
    private static boolean chooseWagons(Stage owner, BuildTrainViewModel viewModel, java.util.List<Choice> cargos) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.initOwner(owner);
        dialog.setTitle("Build Train");
        dialog.setHeaderText(viewModel.wagonLimitText());
        ButtonType build = new ButtonType("Queue Train", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().setAll(build, ButtonType.CANCEL);

        ComboBox<Choice> cargoSelector = new ComboBox<>(FXCollections.observableArrayList(cargos));
        cargoSelector.setCellFactory(list -> choiceCell());
        cargoSelector.setButtonCell(choiceCell());
        ListView<Choice> consist = new ListView<>(viewModel.consist());
        consist.setCellFactory(list -> choiceCell());
        consist.setPrefHeight(150);
        Button add = new Button("Add wagon");
        Button remove = new Button("Remove selected");
        add.setOnAction(event -> viewModel.addWagon(cargoSelector.getValue()));
        remove.setOnAction(event -> viewModel.removeWagon(consist.getSelectionModel().getSelectedIndex()));
        dialog.getDialogPane().setContent(new VBox(8, cargoSelector, consist, new HBox(8, add, remove)));
        boolean queued = dialog.showAndWait().filter(button -> button == build).isPresent();
        consist.setItems(null);
        return queued;
    }

    /**
     * Creates a cell that shows the label of a choice.
     *
     * @return the cell
     */
    static ListCell<Choice> choiceCell() {
        return new ListCell<>() {
            @Override
            protected void updateItem(Choice choice, boolean empty) {
                super.updateItem(choice, empty);
                setText(empty || choice == null ? null : choice.label());
            }
        };
    }
}
