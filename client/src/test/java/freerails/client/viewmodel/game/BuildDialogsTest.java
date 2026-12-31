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

import freerails.client.i18n.Messages;
import freerails.client.service.game.BuildTrainOptions;
import freerails.client.service.game.CargoChoice;
import freerails.client.service.game.IndustryChoice;
import freerails.client.service.game.StationChoice;
import freerails.client.viewmodel.TestGame;
import freerails.model.station.EngineShop;
import freerails.model.terrain.TerrainCategory;
import freerails.model.train.TrainTemplate;
import freerails.model.train.motion.TrainConstants;
import freerails.model.world.TerrainTile;
import freerails.util.geometry.IntPoint2D;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;


import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/** Tests the dialogs that build trains, engine shops, and industries. */
public class BuildDialogsTest {

    private static final IntPoint2D FIRST_STATION = new IntPoint2D(10, 10);
    private static final IntPoint2D CURSOR = new IntPoint2D(5, 5);

    private TestGame game;
    private BuildTrainViewModel trains;
    private ConstructionDialogsViewModel dialogs;

    /** Creates the view models. */
    @BeforeEach
    protected void setUp() {
        game = new TestGame();
        trains = new BuildTrainViewModel(game.actions, game.queries, TestGame.UI, game.errors::add);
        dialogs = new ConstructionDialogsViewModel(game.actions, game.queries, () -> CURSOR, TestGame.UI,
                game.errors::add);
    }

    /** Without an engine shop, as at the start of the test game, no train can be chosen. */
    @Test
    public void testTrainNeedsAnEngineShop() {
        trains.chooseTrain(options -> fail("There is nothing to choose."));
        assertEquals(List.of(Messages.text("build_train.no_shop")), game.errors);
    }

    /** The chosen train is ordered at the engine shop, with the wagons in the chosen order. */
    @Test
    public void testOrdersATrain() {
        BuildTrainOptions options = options();
        List<CargoChoice> cargos = options.cargos();
        trains.addWagon(cargos.get(1));
        trains.addWagon(cargos.get(0));
        trains.addWagon(cargos.get(2));
        trains.addWagon(null);
        trains.removeWagon(0);
        trains.removeWagon(-1);
        trains.removeWagon(2);
        assertEquals(List.of(cargos.get(0), cargos.get(2)), trains.consist());

        trains.order(options.shops().getFirst(), options.engines().get(1));

        assertEquals(List.of(), game.errors);
        EngineShop shop = game.world.getEngineShop(game.player, options.shops().getFirst().id());
        assertEquals(List.of(new TrainTemplate(options.engines().get(1).id(),
                List.of(cargos.get(0).id(), cargos.get(2).id()))), shop.getProduction());

        options();
        assertTrue(trains.consist().isEmpty(), "A new order starts without wagons.");
    }

    /** A train has no more wagons than allowed. */
    @Test
    public void testLimitsTheWagons() {
        CargoChoice cargo = options().cargos().getFirst();
        for (int i = 0; i < TrainConstants.MAX_NUMBER_OF_WAGONS; i++) {
            trains.addWagon(cargo);
        }
        assertEquals(List.of(), game.errors);
        trains.addWagon(cargo);
        assertEquals(TrainConstants.MAX_NUMBER_OF_WAGONS, trains.consist().size());
        assertEquals(List.of(Messages.text("build_train.too_long", TrainConstants.MAX_NUMBER_OF_WAGONS)), game.errors);
    }

    /** An engine shop can be built at each station that has none. */
    @Test
    public void testBuildsEngineShops() {
        List<StationChoice> sites = new ArrayList<>();
        dialogs.chooseEngineShopSite(sites::addAll);
        assertEquals(3, sites.size());

        for (StationChoice site : sites) {
            dialogs.buildEngineShop(site);
        }
        assertEquals(List.of(), game.errors);
        assertEquals(3, game.world.getEngineShops(game.player).size());

        dialogs.chooseEngineShopSite(choices -> fail("Every station has an engine shop."));
        assertEquals(List.of(Messages.text("build_engine_shop.no_site")), game.errors);
        game.errors.clear();
        dialogs.buildEngineShop(sites.getFirst());
        assertEquals(1, game.errors.size(), "The refusal is shown.");
    }

    /** An industry is built on the tile of the map cursor. */
    @Test
    public void testBuildsAnIndustry() {
        game.world.setTile(CURSOR, new TerrainTile(game.world.getTerrains().stream()
                .filter(terrain -> terrain.getCategory() == TerrainCategory.COUNTRY).findFirst().orElseThrow().getId()));
        List<IndustryChoice> industries = new ArrayList<>();
        dialogs.chooseIndustry(industries::addAll);
        IndustryChoice industry = industries.getFirst();

        dialogs.buildIndustry(industry);

        assertEquals(List.of(), game.errors);
        assertEquals(industry.id(), game.world.getTile(CURSOR).terrainTypeId());
        dialogs.buildIndustry(industry);
        assertEquals(List.of("Can only build on clear terrain."), game.errors);
    }

    /** Returns the options to build a train from, with an engine shop at the first station. */
    private BuildTrainOptions options() {
        if (game.world.getEngineShops(game.player).isEmpty()) {
            game.world.addEngineShop(game.player, new EngineShop(0, FIRST_STATION));
        }
        List<BuildTrainOptions> options = new ArrayList<>();
        trains.chooseTrain(options::add);
        return options.getFirst();
    }
}
