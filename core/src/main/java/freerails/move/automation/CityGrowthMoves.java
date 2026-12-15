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


package freerails.move.automation;

import freerails.model.citygrowth.CityGrowth;
import freerails.model.world.TerrainTile;
import freerails.model.world.UnmodifiableWorld;
import freerails.move.CompositeMove;
import freerails.move.Move;
import freerails.move.map.ChangeTileMove;
import freerails.util.geometry.IntPoint2D;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;

/**
 * Creates the move that grows the cities at the end of a year.
 * <p>
 * The growth is random, so only the server creates this move. The move holds the resulting
 * terrain changes, one {@link ChangeTileMove} per tile, and therefore grows the cities the same
 * way in every world it is applied to.
 */
public final class CityGrowthMoves {

    private CityGrowthMoves() {
    }

    /**
     * Plans the growth of the cities and creates the move that makes it.
     *
     * @param world the world whose cities grow
     * @param random the source of the random growth choices
     * @return the move that changes the grown tiles, or empty if city growth is disabled or no
     * city grows
     */
    public static Optional<Move> create(UnmodifiableWorld world, Random random) {
        if (!world.isCityGrowthEnabled()) {
            return Optional.empty();
        }
        Map<IntPoint2D, Integer> plan = new CityGrowth(world, random).plan();
        if (plan.isEmpty()) {
            return Optional.empty();
        }
        List<Move> moves = new ArrayList<>();
        plan.forEach((location, terrainTypeId) -> {
            TerrainTile before = world.getTile(location);
            int variant = world.getTerrain(terrainTypeId).chooseVariant(random);
            moves.add(new ChangeTileMove(location, new TerrainTile(before.trackPiece(), terrainTypeId, variant)));
        });
        return Optional.of(CompositeMove.of(moves));
    }
}
