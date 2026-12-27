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

import freerails.client.i18n.Messages;
import freerails.client.viewmodel.game.ConstructionDialogsViewModel;
import freerails.client.viewmodel.game.ChoiceLabels;
import javafx.stage.Stage;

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
     */
    public static void showBuildEngineShop(Stage owner, ConstructionDialogsViewModel viewModel) {
        viewModel.chooseEngineShopSite(sites -> Choices.choose(owner, Messages.text("build_engine_shop.title"),
                viewModel.engineShopCost(), Messages.text("build_engine_shop.station"), sites,
                ChoiceLabels::of).ifPresent(viewModel::buildEngineShop));
    }

    /**
     * Lets the player choose an industry and builds it on the tile of the map cursor.
     *
     * @param owner the game window
     * @param viewModel the construction dialogs
     */
    public static void showBuildIndustry(Stage owner, ConstructionDialogsViewModel viewModel) {
        viewModel.chooseIndustry(options -> Choices.choose(owner, Messages.text("build_industry.title"),
                Messages.text("build_industry.header"), null, options, ChoiceLabels::of)
                .ifPresent(viewModel::buildIndustry));
    }
}
