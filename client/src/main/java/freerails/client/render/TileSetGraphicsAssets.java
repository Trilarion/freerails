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

package freerails.client.render;

import freerails.client.render.tile.ForestStyleTileRenderer;
import freerails.client.render.tile.RiverStyleTileRenderer;
import freerails.client.render.tile.SpecialTileRenderer;
import freerails.client.render.tile.StandardTileRenderer;
import freerails.client.render.tile.TileRenderer;
import freerails.client.render.tile.TileRendererList;
import freerails.util.color.ARGBColor;
import freerails.model.cargo.Cargo;
import freerails.model.terrain.Terrain;
import freerails.model.train.Engine;
import freerails.client.render.track.TrackPieceRenderer;
import freerails.client.render.track.TrackPieceRendererList;
import freerails.model.world.UnmodifiableWorld;
import freerails.model.terrain.TerrainCategory;
import freerails.client.render.asset.ImageLoader;
import freerails.client.render.asset.TerrainColors;
import freerails.client.render.asset.TileGeometry;
import freerails.client.render.asset.TrainImages;

import java.awt.*;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Implementation of GraphicsAssets whose constructor loads graphics and provides
 * feed back using a ProgressMonitorModel.
 */
public class TileSetGraphicsAssets implements GraphicsAssets {

    private static final String HARBOUR_TERRAIN_NAME = "Harbour";
    private static final String TERRAIN_COLORS_RESOURCE = "/freerails/client/terrain_colors.json";
    private final TileRendererList tileRendererList;
    private final Map<Integer, ARGBColor> terrainColors;
    private final TrackPieceRendererList trackPieceRenderers;
    private final ImageLoader imageLoader;
    private final Map<Integer, TrainImages> wagonImages = new HashMap<>();
    private final Map<Integer, TrainImages> engineImages = new HashMap<>();

    /**
     * Loads the graphics of the default tile set for a world.
     *
     * @param world the game world being queried
     * @throws IOException if the requested I/O operation cannot be completed.
     */
    public TileSetGraphicsAssets(UnmodifiableWorld world) throws IOException {
        imageLoader = new ImageLoader(ImageLoader.GRAPHICS_PATH);
        tileRendererList = loadTileRenderers(world);
        terrainColors = loadTerrainColors(world);

        trackPieceRenderers = loadTrackRenderers(world);

        // rr = new OldTrainImages(world, imageLoader, pm);
        loadTrainImages(world);
    }

    /**
     * Loads the train images.
     * @param world the world
     * @throws IOException if the operation cannot be completed
     */
    private void loadTrainImages(UnmodifiableWorld world) throws IOException {
        // Load wagon images.
        for (Cargo cargo : world.getCargos()) {
            String name = cargo.getName();
            TrainImages ti = new TrainImages(imageLoader, name);
            wagonImages.put(cargo.getId(), ti);
        }

        // Load engine images
        for (Engine engine: world.getEngines()) {
            String name = engine.getName();
            TrainImages trainImages = new TrainImages(imageLoader, name);
            engineImages.put(engine.getId(), trainImages);
        }
    }

    /**
     * Loads the track renderers.
     * @param world the world
     * @return the result of this operation
     * @throws IOException if the operation cannot be completed
     */
    private TrackPieceRendererList loadTrackRenderers(UnmodifiableWorld world) throws IOException {
        return new TrackPieceRendererList(world, imageLoader);
    }

    /**
     * Loads one tile renderer for every terrain type of the world. Harbours are
     * drawn on top of the ocean renderer.
     *
     * @param world the world
     * @return the tile renderers keyed by terrain ID
     * @throws IOException if the graphics for a terrain type cannot be loaded
     */
    private TileRendererList loadTileRenderers(UnmodifiableWorld world) throws IOException {
        Map<Integer, TileRenderer> tileRenderers = new HashMap<>();

        for (Terrain terrainType: world.getTerrains()) {
            if (!isHarbour(terrainType)) {
                tileRenderers.put(terrainType.getId(), loadTileRenderer(world, terrainType));
            }
        }

        TileRenderer oceanTileRenderer = world.getTerrains().stream()
                .filter(terrainType -> terrainType.getCategory() == TerrainCategory.OCEAN && !isHarbour(terrainType))
                .map(terrainType -> tileRenderers.get(terrainType.getId()))
                .findFirst()
                .orElse(null);

        for (Terrain terrainType: world.getTerrains()) {
            if (isHarbour(terrainType)) {
                TileRenderer tr = new SpecialTileRenderer(loadTerrainTiles(terrainType),
                        Set.of(terrainType.getId()), terrainType, oceanTileRenderer);
                tileRenderers.put(terrainType.getId(), tr);
            }
        }

        return new TileRendererList(tileRenderers);
    }

    /**
     * Returns whether the terrain type is drawn as a harbour on top of the ocean.
     *
     * @param terrainType the terrain type
     * @return whether the terrain type is the harbour
     */
    private static boolean isHarbour(Terrain terrainType) {
        return HARBOUR_TERRAIN_NAME.equals(terrainType.getName());
    }

    /**
     * Returns the IDs of the terrain types that a tile of the specified terrain
     * type visually connects to when choosing its image from its neighbours.
     * <p>
     * Every terrain type connects to itself. Water connects as well: river
     * and ocean tiles also connect to all ocean terrain types (including the
     * harbour), and river tiles to all river terrain types, so that rivers flow
     * into the sea and the coast does not appear next to a harbour.
     *
     * @param world the world
     * @param terrainType the terrain type
     * @return the IDs of the connecting terrain types
     */
    private static Set<Integer> connectingTerrainIds(UnmodifiableWorld world, Terrain terrainType) {
        Set<Integer> ids = new HashSet<>();
        ids.add(terrainType.getId());

        TerrainCategory category = terrainType.getCategory();
        if (category == TerrainCategory.RIVER || category == TerrainCategory.OCEAN) {
            for (Terrain terrain : world.getTerrains()) {
                TerrainCategory otherCategory = terrain.getCategory();
                if (otherCategory == TerrainCategory.OCEAN || otherCategory == category) {
                    ids.add(terrain.getId());
                }
            }
        }
        return ids;
    }

    /**
     * Loads the tile renderer for one terrain type. The number of tiles in a row of its image
     * selects the style: river style, forest style, or a single tile.
     *
     * @param world the world
     * @param terrainType the terrain type
     * @return the tile renderer
     * @throws IOException if the image does not exist or has a number of tiles that fits no style
     */
    private TileRenderer loadTileRenderer(UnmodifiableWorld world, Terrain terrainType) throws IOException {
        Set<Integer> typesTreatedAsTheSame = connectingTerrainIds(world, terrainType);

        Image[][] tiles = loadTerrainTiles(terrainType);
        return switch (tiles[0].length) {
            case RiverStyleTileRenderer.TILES -> new RiverStyleTileRenderer(tiles, typesTreatedAsTheSame, terrainType);
            case ForestStyleTileRenderer.TILES -> new ForestStyleTileRenderer(tiles, typesTreatedAsTheSame, terrainType);
            case 1 -> new StandardTileRenderer(tiles, typesTreatedAsTheSame, terrainType);
            default -> throw new IOException("The image " + terrainFile(terrainType) + " has " + tiles[0].length
                    + " tiles in a row instead of 1, " + ForestStyleTileRenderer.TILES + ", or "
                    + RiverStyleTileRenderer.TILES + '.');
        };
    }

    /**
     * Loads the tiles of a terrain type.
     *
     * @param terrainType the terrain type
     * @return the tiles of each variant
     * @throws IOException if the image does not exist or does not have one row for each variant
     */
    private Image[][] loadTerrainTiles(Terrain terrainType) throws IOException {
        Image[][] tiles = imageLoader.getTiles(terrainFile(terrainType), TileGeometry.TILE_PIXEL_SIZE);
        if (tiles.length != terrainType.getVariants()) {
            throw new IOException("The image " + terrainFile(terrainType) + " has " + tiles.length
                    + " rows instead of " + terrainType.getVariants() + ", one for each variant.");
        }
        return tiles;
    }

    /**
     * Returns the image of a terrain type, relative to the graphics folder.
     *
     * @param terrainType the terrain type
     * @return the file name
     */
    private static String terrainFile(Terrain terrainType) {
        return "terrain/" + terrainType.getName() + ".png";
    }

    /**
     * Returns whether validate.
     * @param world the world
     * @return whether validate
     */
    @Override
    public boolean validate(UnmodifiableWorld world) {
        return tileRendererList.validate(world)
                && trackPieceRenderers.validate(world)
                && terrainColors.keySet().equals(terrainIds(world));
    }

    /**
     * Returns the overview map colors keyed by terrain ID.
     *
     * @return the terrain colors
     */
    @Override
    public Map<Integer, ARGBColor> getTerrainColors() {
        return terrainColors;
    }

    /**
     * Loads the overview map color of every terrain type of the world. The
     * colors are client resources keyed by terrain name, like the terrain
     * images, and are returned keyed by the world's terrain IDs.
     *
     * @param world the world
     * @return the terrain colors keyed by terrain ID
     * @throws IOException if the colors cannot be read or a terrain type has no color
     */
    private static Map<Integer, ARGBColor> loadTerrainColors(UnmodifiableWorld world) throws IOException {
        Map<String, ARGBColor> colorsByName;
        try (InputStream in = TileSetGraphicsAssets.class.getResourceAsStream(TERRAIN_COLORS_RESOURCE)) {
            if (in == null) {
                throw new IOException("Missing resource " + TERRAIN_COLORS_RESOURCE);
            }
            colorsByName = TerrainColors.load(in);
        }

        Map<Integer, ARGBColor> colorsById = new HashMap<>();
        for (Terrain terrainType : world.getTerrains()) {
            ARGBColor color = colorsByName.get(terrainType.getName());
            if (color == null) {
                throw new IOException("No overview map color for terrain type " + terrainType.getName()
                        + " in " + TERRAIN_COLORS_RESOURCE);
            }
            colorsById.put(terrainType.getId(), color);
        }
        return Map.copyOf(colorsById);
    }

    /**
     * Returns the IDs of the world's terrain types.
     *
     * @param world the world
     * @return the terrain type IDs
     */
    private static Set<Integer> terrainIds(UnmodifiableWorld world) {
        Set<Integer> ids = new HashSet<>();
        for (Terrain terrainType : world.getTerrains()) {
            ids.add(terrainType.getId());
        }
        return ids;
    }

    /**
     * Returns the image.
     *
     * @param relativeFilename the relative filename parameter
     * @return the image produced by this method
     * @throws IOException if the requested I/O operation cannot be completed.
     */
    @Override
    public Image getImage(String relativeFilename) throws IOException {
        return imageLoader.getImage(relativeFilename);
    }

    /**
     * Returns the tile renderers for the terrain types.
     *
     * @return the tile renderer list
     */
    @Override
    public TileRendererList getTileRendererList() {
        return tileRendererList;
    }

    /**
     * Returns the track piece view.
     *
     * @param i the index of the item
     * @return the track piece view produced by this method
     */
    @Override
    public TrackPieceRenderer getTrackPieceRenderer(int i) {
        return trackPieceRenderers.getTrackPieceRenderer(i);
    }

    /**
     * Returns the wagon images.
     *
     * @param cargoTypeId the cargo type id parameter
     * @return the wagon images produced by this method
     */
    @Override
    public TrainImages getWagonImages(int cargoTypeId) {
        TrainImages trainImages = wagonImages.get(cargoTypeId);
        if (trainImages == null) {
            throw new IllegalArgumentException("Unknown cargo type ID: " + cargoTypeId);
        }
        return trainImages;
    }

    /**
     * Returns the engine images.
     *
     * @param type the type parameter
     * @return the engine images produced by this method
     */
    @Override
    public TrainImages getEngineImages(int type) {
        return engineImages.get(type);
    }

    /**
     * Returns the scaled image.
     *
     * @param relativeFilename the relative filename parameter
     * @param height the height parameter
     * @return the scaled image produced by this method
     * @throws IOException if the requested I/O operation cannot be completed.
     */
    @Override
    public Image getScaledImage(String relativeFilename, int height) throws IOException {
        return imageLoader.getScaledImage(relativeFilename, height);
    }
}