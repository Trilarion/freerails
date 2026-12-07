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

package freerails.client;

import freerails.client.session.GameSessionImpl;
import freerails.client.service.construction.StationPlacement;
import freerails.client.service.construction.BuildSettings;
import freerails.client.service.construction.StationBuilder;
import freerails.client.service.construction.TrackBuilder;
import freerails.model.world.UnmodifiableWorld;

import java.util.function.Consumer;

/**
 * Provides toolkit-independent access to game actions and build workflows.
 */
public class ActionRoot {

    private StationPlacement stationPlacement;
    private TrackBuilder trackBuilder;

    /**
     * Creates an action root for the active game client.
     */
    public ActionRoot() {}

    /**
     * Returns the station build model.
     *
     * @return the station build model produced by this method
     */
    public StationPlacement getStationPlacement() {
        return stationPlacement;
    }

    /**
     * Returns the track move producer.
     *
     * @return the track move producer produced by this method
     */
    public TrackBuilder getTrackBuilder() {
        return trackBuilder;
    }

    /**
     * Call this method when a new game is started or a game is loaded.
     *
     * @param gameSession the loaded game
     * @param settings the build settings of the game
     * @param cursorMessages receives the message to show at the cursor after building
     */
    public void setup(GameSessionImpl gameSession, BuildSettings settings, Consumer<String> cursorMessages) {
        UnmodifiableWorld world = gameSession.getWorld();

        if (!world.getTrackTypes().isEmpty()) {
            trackBuilder = new TrackBuilder(gameSession, settings);
            stationPlacement = new StationPlacement(
                    new StationBuilder(gameSession), gameSession, settings, cursorMessages);
        }
    }

}