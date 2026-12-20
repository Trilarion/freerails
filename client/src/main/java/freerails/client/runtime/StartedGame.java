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

package freerails.client.runtime;

import freerails.client.render.SideOnImages;
import freerails.client.render.frame.MapFrameRenderer;
import freerails.client.service.construction.ConstructionService;
import freerails.client.service.game.TrackChoice;
import freerails.util.geometry.IntPoint2D;

import java.util.List;

/**
 * What the user interface needs of a new game.
 *
 * @param playerName the name of the local player
 * @param mapSize the size of the map in tiles
 * @param construction the construction services of the game
 * @param renderer draws the map
 * @param trackTypes the track types that can be built
 * @param startTile where the map cursor starts: the player's most recently built station, or
 *     else the land tile nearest the center of the map
 * @param sideOnImages the side-on pictures of the engines and wagons
 */
public record StartedGame(String playerName, IntPoint2D mapSize, ConstructionService construction,
                          MapFrameRenderer renderer, List<TrackChoice> trackTypes, IntPoint2D startTile,
                          SideOnImages sideOnImages) {
}
