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
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */

package freerails.client.render.track;

import freerails.io.scenario.ScenarioJson;
import freerails.model.track.TrackType;
import freerails.util.TestUtils;
import freerails.client.render.asset.ImageLoader;
import freerails.client.render.asset.TrackTiles;
import org.junit.jupiter.api.Test;


import java.util.SortedSet;

import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Tests the renderer of the track pieces.
 */
public class TrackPieceRendererImplTest {

    /**
     * Tests that every valid configuration of every bundled track type has a
     * tile, so missing graphics are found before a game is started.
     *
     * @throws Exception if the track types or a tile cannot be loaded
     */
    @Test
    public void testBundledTrackTypesHaveATileForEveryValidConfiguration() throws Exception {
        SortedSet<TrackType> trackTypes = TestUtils.loadResource("/freerails/data/scenario/track_types.json",
                in -> ScenarioJson.loadSet(in, TrackType.class));
        TrackTiles tiles = TrackTiles.load();
        ImageLoader imageLoader = new ImageLoader(ImageLoader.GRAPHICS_PATH);

        for (TrackType trackType : trackTypes) {
            assertFalse(trackType.getValidTrackConfigurations().isEmpty());
            // Fails if a tile is missing.
            new TrackPieceRendererImpl(trackType, tiles, imageLoader);
        }
    }
}
