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

package freerails.model.track;

import freerails.model.economy.Money;
import freerails.model.terrain.TerrainCategory;
import freerails.util.TestUtils;
import org.junit.jupiter.api.Test;


import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests track type behavior.
 */
public class TrackTypeTest {

    /**
     * Tests definition collections are copied and derived configurations are immutable behavior.
     */
    @Test
    public void testDefinitionCollectionsAreCopiedAndDerivedConfigurationsAreImmutable() {
        Set<TrackProperty> properties = new HashSet<>(Set.of(TrackProperty.SINGLE));
        Set<TerrainCategory> validTerrainCategories = new HashSet<>(Set.of(TerrainCategory.COUNTRY));
        Set<String> validTrackConfigurations = new HashSet<>(Set.of("00000001"));
        TrackType trackType = new TrackType(1, "single", TrackCategory.TRACK, properties,
                Money.ZERO, Money.ZERO, Money.ZERO, validTerrainCategories, validTrackConfigurations);

        properties.clear();
        properties.add(TrackProperty.DOUBLE);
        validTerrainCategories.clear();
        validTrackConfigurations.clear();
        validTrackConfigurations.add("11111111");

        assertTrue(trackType.hasProperty(TrackProperty.SINGLE));
        assertFalse(trackType.hasProperty(TrackProperty.DOUBLE));
        assertTrue(trackType.canBuildOnThisTerrainType(TerrainCategory.COUNTRY));

        trackType.validate();

        TrackConfiguration validConfiguration = TrackConfiguration.from8bitTemplate(0b00000001);
        assertTrue(trackType.trackPieceIsLegal(validConfiguration));
        assertFalse(trackType.trackPieceIsLegal(TrackConfiguration.from8bitTemplate(0b11111111)));
        assertThrowsUnsupportedOperation(() -> trackType.getValidTrackConfigurations().clear());
    }

    /**
     * Tests track types reject configurations with no directional connections.
     */
    @Test
    public void testEmptyConfigurationIsRejected() {
        TestUtils.assertThrows(IllegalArgumentException.class, () -> new TrackType(1, "single",
                TrackCategory.TRACK, Set.of(TrackProperty.SINGLE), Money.ZERO, Money.ZERO, Money.ZERO,
                Set.of(TerrainCategory.COUNTRY), Set.of("00000000")));
    }

    /**
     * Tests that only station types are selected, in their original order.
     */
    @Test
    public void testStationTypes() {
        TrackType track = trackType(1, TrackCategory.TRACK);
        TrackType terminal = trackType(2, TrackCategory.STATION);
        TrackType bridge = trackType(3, TrackCategory.BRIDGE);
        TrackType depot = trackType(4, TrackCategory.STATION);

        assertEquals(List.of(terminal, depot), TrackType.stationTypes(List.of(track, terminal, bridge, depot)));
        assertEquals(List.of(), TrackType.stationTypes(List.of(track, bridge)));
    }

    /**
     * Creates a track type of a category.
     *
     * @param id the track type ID
     * @param category the category
     * @return the track type
     */
    private static TrackType trackType(int id, TrackCategory category) {
        return new TrackType(id, "type" + id, category, Set.of(TrackProperty.SINGLE), Money.ZERO,
                Money.ZERO, Money.ZERO, Set.of(TerrainCategory.COUNTRY), Set.of("00000001"));
    }

    /**
     * Asserts throws unsupported operation.
     * @param action the action to use in the test.
     */
    private static void assertThrowsUnsupportedOperation(Runnable action) {
        TestUtils.assertThrows(UnsupportedOperationException.class, action::run);
    }
}
