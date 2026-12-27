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
import freerails.model.economy.EconomyConstants;
import freerails.move.MoveStatus;
import freerails.util.geometry.IntPoint2D;
import freerails.client.service.game.StationChoice;
import freerails.client.format.MoneyFormatter;
import freerails.client.service.game.IndustryChoice;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * The options and commands of the dialogs that build engine shops and industries. Confined to the
 * user interface thread.
 */
public final class ConstructionDialogsViewModel {

    private final GameActions actions;
    private final GameQueries queries;
    private final Supplier<IntPoint2D> cursor;
    private final UiExecutor ui;
    private final Consumer<String> errors;

    /**
     * Creates the view model.
     *
     * @param actions builds
     * @param queries reads the options
     * @param cursor the tile of the map cursor, on which industries are built
     * @param ui the user interface thread
     * @param errors shows an error to the player
     */
    public ConstructionDialogsViewModel(GameActions actions, GameQueries queries, Supplier<IntPoint2D> cursor,
                                        UiExecutor ui, Consumer<String> errors) {
        this.actions = Objects.requireNonNull(actions, "actions");
        this.queries = Objects.requireNonNull(queries, "queries");
        this.cursor = Objects.requireNonNull(cursor, "cursor");
        this.ui = Objects.requireNonNull(ui, "ui");
        this.errors = Objects.requireNonNull(errors, "errors");
    }

    /**
     * Returns the text describing the cost of an engine shop.
     *
     * @return the text
     */
    public String engineShopCost() {
        return Messages.text("build_engine_shop.cost",
                MoneyFormatter.format(EconomyConstants.ENGINE_SHOP_BUILD_COST));
    }

    /**
     * Lets the player choose where to build an engine shop.
     *
     * @param choose receives the stations without an engine shop, if there are any
     */
    public void chooseEngineShopSite(Consumer<List<StationChoice>> choose) {
        UiResults.offer(queries.engineShopSites(), ui,
                Messages.text("build_engine_shop.no_site"), choose, errors);
    }

    /**
     * Builds an engine shop.
     *
     * @param station the station
     */
    public void buildEngineShop(StationChoice station) {
        report(actions.buildEngineShop(station.location()));
    }

    /**
     * Lets the player choose an industry to build.
     *
     * @param choose receives the industries, if any can be built
     */
    public void chooseIndustry(Consumer<List<IndustryChoice>> choose) {
        UiResults.offer(queries.industryOptions(), ui, Messages.text("build_industry.none"), choose, errors);
    }

    /**
     * Builds an industry on the tile of the map cursor.
     *
     * @param industry the industry's terrain type
     */
    public void buildIndustry(IndustryChoice industry) {
        report(actions.buildIndustry(cursor.get(), industry.id()));
    }

    /**
     * Shows the failure of a build.
     *
     * @param result the result
     */
    private void report(CompletableFuture<MoveStatus> result) {
        UiResults.handle(result, ui, status -> {
            if (!status.isSuccess()) {
                errors.accept(status.getMessage());
            }
        }, errors);
    }
}
