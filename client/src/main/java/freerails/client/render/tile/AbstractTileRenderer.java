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
 * AbstractTileRenderer.java
 *
 */
package freerails.client.render.tile;

import freerails.client.render.asset.ZoomLevel;
import freerails.client.render.asset.ZoomedImage;
import freerails.model.world.TerrainTile;
import freerails.model.terrain.Terrain;
import freerails.util.geometry.IntPoint2D;
import freerails.model.world.UnmodifiableWorld;

import java.awt.*;
import java.util.Arrays;
import java.util.Objects;
import java.util.Set;

/**
 * Encapsulates the visible properties of a tile.
 */
public abstract class AbstractTileRenderer implements TileRenderer {

    private final Set<Integer> typesTreatedAsSame;
    private final Terrain terrainType;
    private final ZoomedImage[][] tileIcons;

    /**
     * Creates an abstract tile renderer instance.
     *
     * @param terrainType the terrain type
     * @param typesTreatedAsSame IDs of the terrain types that neighbouring tiles connect to
     * @param tileIcons for each variant of the terrain type, the tile icons that
     *                  {@link #selectTileIconIndex} chooses from
     * @param numberTileIcons the number of tile icons the style needs for each variant
     * @throws IllegalArgumentException if there is no variant or the number of tile icons is different
     */
    protected AbstractTileRenderer(Terrain terrainType, Set<Integer> typesTreatedAsSame, Image[][] tileIcons,
                                   int numberTileIcons) {
        if (tileIcons.length == 0) {
            throw new IllegalArgumentException("The terrain type " + terrainType.getName() + " has no tiles.");
        }
        for (Image[] variant : tileIcons) {
            if (variant.length != numberTileIcons) {
                throw new IllegalArgumentException("The terrain type " + terrainType.getName() + " has "
                        + variant.length + " tiles instead of " + numberTileIcons + '.');
            }
        }
        this.terrainType = Objects.requireNonNull(terrainType);
        this.typesTreatedAsSame = Set.copyOf(Objects.requireNonNull(typesTreatedAsSame));
        this.tileIcons = Arrays.stream(tileIcons)
                .map(variant -> Arrays.stream(variant).map(ZoomedImage::new).toArray(ZoomedImage[]::new))
                .toArray(ZoomedImage[][]::new);
    }

    /**
     * Performs the render operation.
     *
     * @param g the graphics context used for drawing
     * @param zoom the zoom level
     * @param renderLocation the pixel position of the tile
     * @param mapLocation the map coordinate
     * @param world the game world being queried
     */
    @Override
    public void render(Graphics g, ZoomLevel zoom, IntPoint2D renderLocation, IntPoint2D mapLocation, UnmodifiableWorld world) {
        g.drawImage(getIcon(mapLocation, world).at(zoom), renderLocation.x(), renderLocation.y(), null);
    }

    /**
     * Returns the terrain type name.
     * @return the terrain type name
     */
    public String getTerrainTypeName() {
        return terrainType.getName();
    }

    /**
     * Returns an icon for the tile at x,y, which depends on the variant of the tile and may also depend on the
     * terrain types of the surrounding tiles.
     *
     * @param mapLocation the map coordinate
     * @param world the game world being queried
     * @return the icon for the tile, never {@code null}
     */
    protected ZoomedImage getIcon(IntPoint2D mapLocation, UnmodifiableWorld world) {
        int index = selectTileIconIndex(mapLocation, world);
        // Another terrain type with more variants may be drawn on top, such as a harbour on the ocean.
        int variant = world.getTile(mapLocation).variant() % tileIcons.length;
        return Objects.requireNonNull(tileIcons[variant][index], String.format("TileRenderer.getIcon: icon at index %d is null", index));
    }

    /**
     * Which of the stored icons to use for that specific map location. May also depend on surrounding icons.
     *
     * @param mapLocation the map coordinate
     * @param world the game world being queried
     * @return the tile icon index produced by this method
     */
    protected abstract int selectTileIconIndex(IntPoint2D mapLocation, UnmodifiableWorld world);

    /**
     * Checks whether the tile at the specified location connects to this
     * renderer's terrain, that is whether its terrain type is one of the types
     * treated as the same.
     * <p>
     * A tile off the map counts as a match. This stops coast appearing where
     * the ocean meets the map edge.
     *
     * @param location the location
     * @param world the world
     * @return 1 if the tile connects, otherwise 0
     */
    protected int checkTile(IntPoint2D location, UnmodifiableWorld world) {
        IntPoint2D mapSize = world.getMapSize();
        if (!location.below(mapSize) || !location.aboveOrEqual(IntPoint2D.ZERO)) {
            return 1;
        }
        TerrainTile terrainTile = world.getTile(location);
        return typesTreatedAsSame.contains(terrainTile.terrainTypeId()) ? 1 : 0;
    }
}
