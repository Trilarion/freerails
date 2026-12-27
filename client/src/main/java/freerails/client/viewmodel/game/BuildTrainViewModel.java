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
import freerails.client.i18n.Messages;
import freerails.client.service.game.GameActions;
import freerails.client.service.game.GameQueries;
import freerails.client.viewmodel.UiResults;
import freerails.model.train.TrainConfiguration;
import freerails.model.train.motion.TrainConstants;
import freerails.client.service.game.BuildTrainOptions;
import freerails.client.service.game.CargoChoice;
import freerails.client.service.game.EngineChoice;
import freerails.client.service.game.ShopChoice;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import java.util.Objects;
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
    private final ObservableList<CargoChoice> consist = FXCollections.observableArrayList();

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
     * Starts a new order: empties the consist and lets the player choose, or says what is
     * missing to build a train.
     *
     * @param choose receives the shops, engines, and wagon types
     */
    public void chooseTrain(Consumer<BuildTrainOptions> choose) {
        consist.clear();
        UiResults.handle(queries.buildTrainOptions(), ui, options -> {
            if (options.shops().isEmpty()) {
                errors.accept(Messages.text("build_train.no_shop"));
            } else if (options.engines().isEmpty() || options.cargos().isEmpty()) {
                errors.accept(Messages.text("build_train.no_types"));
            } else {
                choose.accept(options);
            }
        }, errors);
    }

    /**
     * Returns the wagons of the train.
     *
     * @return the wagons' cargo types
     */
    public ObservableList<CargoChoice> consist() {
        return consist;
    }

    /**
     * Returns the heading of the wagon choice.
     *
     * @return the text
     */
    public String wagonLimitText() {
        return Messages.text("build_train.wagon_limit", TrainConstants.MAX_NUMBER_OF_WAGONS);
    }

    /**
     * Adds a wagon, unless the train has the most wagons it may have.
     *
     * @param cargo the wagon's cargo type, or {@code null} if none is selected
     */
    public void addWagon(CargoChoice cargo) {
        if (cargo == null) {
            return;
        }
        if (!TrainConfiguration.canAddWagon(consist)) {
            errors.accept(Messages.text("build_train.too_long", TrainConstants.MAX_NUMBER_OF_WAGONS));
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
    public void order(ShopChoice shop, EngineChoice engine) {
        UiResults.handle(actions.orderTrain(shop.id(), engine.id(), consist.stream().map(CargoChoice::id).toList()), ui,
                status -> {
                    if (!status.isSuccess()) {
                        errors.accept(status.getMessage());
                    }
                }, errors);
    }
}
