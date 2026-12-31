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

/*
 *
 */
package freerails.move.station;

import freerails.model.station.EngineShop;
import freerails.model.train.TrainTemplate;
import freerails.util.geometry.IntPoint2D;
import freerails.model.WorldGenerator;
import freerails.move.AbstractMoveTestCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Junit TestCase for ChangeEngineShopProductionMove.
 */
public class ChangeEngineShopProductionMoveTest extends AbstractMoveTestCase {

    private List<TrainTemplate> after;
    private int engineType;
    private final List<Integer> wagons = new ArrayList<>();

    /**
     * Initializes the fixture before each test.
     * @throws Exception if the set up operation fails.
     */
    @BeforeEach
    @Override
    protected void setUp() throws Exception {
        super.setUp();
        getWorld().addEngineShop(WorldGenerator.TEST_PLAYER, new EngineShop(0, IntPoint2D.ZERO));

        engineType = getWorld().getEngines().iterator().next().getId();
        int wagonType = getWorld().getCargos().iterator().next().getId();
        after = List.of(new TrainTemplate(engineType, Arrays.asList(wagonType, wagonType)));
    }

    /**
     * Tests move behavior.
     */
    @Test
    public void testMove() {
        ChangeEngineShopProductionMove m;

        // Should fail because engine shop 6 does not exist.
        m = new ChangeEngineShopProductionMove(WorldGenerator.TEST_PLAYER, 6, after);
        assertMoveNotApplicable(m);

        // Should fail because the engine type does not exist.
        m = new ChangeEngineShopProductionMove(
                WorldGenerator.TEST_PLAYER, 0, List.of(new TrainTemplate(Integer.MAX_VALUE, List.of())));
        assertMoveNotApplicable(m);

        // Should go through
        m = new ChangeEngineShopProductionMove(WorldGenerator.TEST_PLAYER, 0, after);

        // It should be repeatable.
        assertOkAndRepeatable(m);

        assertSurvivesSerialisation(m);
    }

    /**
     * Tests production at engine shop equals behavior.
     */
    @Test
    public void testProductionAtEngineShopEquals() {
        TrainTemplate b = new TrainTemplate(engineType, wagons);
        TrainTemplate c = new TrainTemplate(engineType, wagons);
        assertEquals(c, b);
        assertEquals(b, c);
    }
}