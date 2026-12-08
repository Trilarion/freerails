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

package freerails.client.viewmodel.game;

import freerails.client.concurrent.UiExecutor;
import freerails.client.service.game.GameActions;
import freerails.client.service.game.GameQueries;
import freerails.client.service.game.GameQueries.BuildTrainOptions;
import freerails.client.service.game.GameQueries.Choice;
import freerails.client.viewmodel.UiResults;
import freerails.model.train.TrainConfiguration;
import freerails.model.train.motion.TrainConstants;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/**
 * Builds a train: the engine shop, the engine, and the wagons. Confined to the user interface
 * thread.
 */
public final class BuildTrainViewModel {

    private final GameActions actions;
    private final GameQueries queries;
    private final UiExecutor ui;
    private final Consumer<String> errors;
    private final ObservableList<Choice> consist = FXCollections.observableArrayList();

    /**
     * Creates the view model.
     *
     * @param actions orders the train
     * @param queries reads the options
     * @param ui the user interface thread
     * @param errors shows an error to the player
     */
    public BuildTrainViewModel(GameActions actions, GameQueries queries, UiExecutor ui, Consumer<String> errors) {
        this.actions = Objects.requireNonNull(actions, "actions");
        this.queries = Objects.requireNonNull(queries, "queries");
        this.ui = Objects.requireNonNull(ui, "ui");
        this.errors = Objects.requireNonNull(errors, "errors");
    }

    /**
     * Returns the engine shops, engines, and wagon types; it also empties the consist.
     *
     * @return the options, on the user interface thread
     */
    public CompletableFuture<BuildTrainOptions> options() {
        consist.clear();
        return UiResults.onUi(queries.buildTrainOptions(), ui);
    }

    /**
     * Returns the wagons of the train.
     *
     * @return the wagons' cargo types
     */
    public ObservableList<Choice> consist() {
        return consist;
    }

    /**
     * Returns the heading of the wagon choice.
     *
     * @return the text
     */
    public String wagonLimitText() {
        return "Add up to " + TrainConstants.MAX_NUMBER_OF_WAGONS + " wagons";
    }

    /**
     * Adds a wagon, unless the train has the most wagons it may have.
     *
     * @param cargo the wagon's cargo type, or {@code null} if none is selected
     */
    public void addWagon(Choice cargo) {
        if (cargo == null) {
            return;
        }
        if (!TrainConfiguration.canAddWagon(consist)) {
            errors.accept("The maximum train length is " + TrainConstants.MAX_NUMBER_OF_WAGONS + " wagons.");
            return;
        }
        consist.add(cargo);
    }

    /**
     * Removes a wagon.
     *
     * @param index the wagon's index, or a negative number if none is selected
     */
    public void removeWagon(int index) {
        if (index >= 0 && index < consist.size()) {
            consist.remove(index);
        }
    }

    /**
     * Orders the train at an engine shop.
     *
     * @param shop the engine shop
     * @param engine the engine
     */
    public void order(Choice shop, Choice engine) {
        UiResults.handle(actions.orderTrain(shop.id(), engine.id(), consist.stream().map(Choice::id).toList()), ui,
                status -> {
                    if (!status.isSuccess()) {
                        errors.accept(status.getMessage());
                    }
                }, errors);
    }
}
