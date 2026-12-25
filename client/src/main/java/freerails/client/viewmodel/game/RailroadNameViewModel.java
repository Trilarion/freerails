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
import freerails.client.viewmodel.UiResults;
import javafx.beans.property.ReadOnlyStringProperty;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

import java.util.Objects;
import java.util.function.Consumer;

/**
 * The dialog that renames the player's railroad. Confined to the user interface thread.
 */
public final class RailroadNameViewModel {

    private final GameActions actions;
    private final GameQueries queries;
    private final UiExecutor ui;
    private final Consumer<String> errors;
    private final StringProperty name = new SimpleStringProperty(this, "name", "");
    private final ReadOnlyStringWrapper problem = new ReadOnlyStringWrapper(this, "problem", "");

    /**
     * Creates the view model.
     *
     * @param actions renames the railroad
     * @param queries reads the current name
     * @param ui the user interface thread
     * @param errors shows an error to the player
     */
    public RailroadNameViewModel(GameActions actions, GameQueries queries, UiExecutor ui, Consumer<String> errors) {
        this.actions = Objects.requireNonNull(actions, "actions");
        this.queries = Objects.requireNonNull(queries, "queries");
        this.ui = Objects.requireNonNull(ui, "ui");
        this.errors = Objects.requireNonNull(errors, "errors");
        name.addListener((observable, oldValue, newValue) -> problem.set(""));
    }

    /**
     * Returns the name as the player edits it.
     *
     * @return the property
     */
    public StringProperty nameProperty() {
        return name;
    }

    /**
     * Returns why the name was refused.
     *
     * @return the property, empty until a name is refused and once the player edits it again
     */
    public ReadOnlyStringProperty problemProperty() {
        return problem.getReadOnlyProperty();
    }

    /**
     * Reads the current name and then opens the dialog.
     *
     * @param show shows the dialog
     */
    public void open(Runnable show) {
        UiResults.handle(queries.railroadName(), ui, current -> {
            name.set(current);
            problem.set("");
            show.run();
        }, errors);
    }

    /**
     * Gives the railroad the edited name, or shows why it cannot have it.
     *
     * @param done runs once the railroad is renamed
     */
    public void rename(Runnable done) {
        UiResults.handle(actions.renameRailroad(name.get()), ui, status -> {
            if (status.isSuccess()) {
                done.run();
            } else {
                problem.set(status.getMessage());
            }
        }, problem::set);
    }
}
