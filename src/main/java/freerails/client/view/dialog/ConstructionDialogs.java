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
import freerails.client.viewmodel.game.ConstructionDialogsViewModel;
import javafx.stage.Stage;

import java.util.function.Consumer;

/**
 * The dialogs that build an engine shop at a station and an industry on the cursor tile. Each
 * opens once its options are read.
 */
public final class ConstructionDialogs {

    private ConstructionDialogs() {
    }

    /**
     * Lets the player choose a station and builds an engine shop there.
     *
     * @param owner the game window
     * @param viewModel the construction dialogs
     * @param errors shows an error to the player
     */
    public static void showBuildEngineShop(Stage owner, ConstructionDialogsViewModel viewModel,
                                           Consumer<String> errors) {
        viewModel.engineShopSites().thenAccept(sites -> {
            if (sites.isEmpty()) {
                errors.accept("Build a station first, or all stations already have an engine shop.");
                return;
            }
            Choices.choose(owner, "Build Engine Shop", viewModel.engineShopCost(), "Choose a station:", sites,
                    site -> site.label()).ifPresent(viewModel::buildEngineShop);
        }).exceptionally(error -> {
            errors.accept(UiResults.message(error));
            return null;
        });
    }

    /**
     * Lets the player choose an industry and builds it on the tile of the map cursor.
     *
     * @param owner the game window
     * @param viewModel the construction dialogs
     * @param errors shows an error to the player
     */
    public static void showBuildIndustry(Stage owner, ConstructionDialogsViewModel viewModel,
                                         Consumer<String> errors) {
        viewModel.industryOptions().thenAccept(options -> {
            if (options.isEmpty()) {
                errors.accept("No industries can be built in this game.");
                return;
            }
            Choices.choose(owner, "Build Industry", "Choose an industry for the selected map tile", null,
                    options, option -> option.label()).ifPresent(viewModel::buildIndustry);
        }).exceptionally(error -> {
            errors.accept(UiResults.message(error));
            return null;
        });
    }
}
