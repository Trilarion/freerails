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

package freerails.model.station;

import freerails.util.serialization.SerializationUtils;
import freerails.model.train.TrainTemplate;
import freerails.util.geometry.IntPoint2D;
import freerails.util.TestUtils;
import org.junit.jupiter.api.Test;


import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests engine shop behavior.
 */
public class EngineShopTest {

    /**
     * Tests production queue is copied and unmodifiable behavior.
     */
    @Test
    public void testProductionQueueIsCopiedAndUnmodifiable() {
        List<TrainTemplate> templates = new ArrayList<>(List.of(new TrainTemplate(4, List.of(7))));
        EngineShop shop = new EngineShop(2, IntPoint2D.ZERO);
        shop.setProduction(templates);
        templates.clear();

        assertEquals(List.of(new TrainTemplate(4, List.of(7))), shop.getProduction());
        TestUtils.assertThrows(UnsupportedOperationException.class, () -> shop.getProduction().clear());
    }

    /**
     * Tests engine shop survives serialization behavior.
     */
    @Test
    public void testEngineShopSurvivesSerialization() {
        EngineShop shop = new EngineShop(2, new IntPoint2D(3, 4));
        shop.setProduction(List.of(new TrainTemplate(4, List.of(7, 8))));

        EngineShop copy = (EngineShop) SerializationUtils.cloneBySerialisation(shop);

        assertEquals(shop.getId(), copy.getId());
        assertEquals(shop.getLocation(), copy.getLocation());
        assertEquals(shop.getProduction(), copy.getProduction());
    }
}
