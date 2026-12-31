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

package freerails.model.construction;

import freerails.model.WorldGenerator;
import freerails.model.map.TileTransition;
import freerails.model.world.TerrainTile;
import freerails.model.world.World;
import freerails.util.geometry.IntPoint2D;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;


import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests how {@link BuildTrackStrategy} selects the track types of a track section.
 */
public class BuildTrackStrategyTest {

    private static final int GRASSLAND = 0;
    private static final int OCEAN = 4;
    private static final IntPoint2D LAND = new IntPoint2D(4, 5);
    private static final IntPoint2D NEXT_TO_OCEAN = new IntPoint2D(5, 5);
    private World world;
    private BuildTrackStrategy strategy;

    /**
     * Creates a world with an ocean tile east of {@link #NEXT_TO_OCEAN} and a strategy whose only
     * track type cannot be built on ocean.
     */
    @BeforeEach
    protected void setUp() {
        world = WorldGenerator.testWorld(true);
        world.setTile(new IntPoint2D(6, 5), new TerrainTile(OCEAN));
        strategy = BuildTrackStrategy.getMultipleRuleInstance(List.of(0), world);
    }

    /** Both tiles of a section on land get the selected track type. */
    @Test
    public void testSectionRulesOnLand() {
        assertEquals(GRASSLAND, world.getTile(LAND).terrainTypeId());
        assertEquals(new BuildTrackStrategy.SectionTrackTypes(0, 0),
                strategy.getSectionRules(world, LAND, TileTransition.EAST));
        assertEquals(Optional.empty(), strategy.checkSection(world, LAND, TileTransition.EAST));
    }

    /** A tile whose terrain has no track type is reported with the terrain's name. */
    @Test
    public void testSectionIntoOcean() {
        assertEquals(new BuildTrackStrategy.SectionTrackTypes(0, -1),
                strategy.getSectionRules(world, NEXT_TO_OCEAN, TileTransition.EAST));
        assertEquals(Optional.of("None of the selected track types can be built on Ocean"),
                strategy.checkSection(world, NEXT_TO_OCEAN, TileTransition.EAST));
    }
}
