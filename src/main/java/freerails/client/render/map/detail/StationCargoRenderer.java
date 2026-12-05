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

package freerails.client.render.map.detail;

import freerails.client.render.asset.TileGeometry;
import freerails.client.ModelRootProperty;
import freerails.client.render.asset.GraphicsAssets;
import freerails.model.cargo.*;
import freerails.model.world.*;
import freerails.client.render.map.Painter;
import freerails.client.session.GameSession;
import freerails.model.player.Player;
import freerails.model.station.Station;
import freerails.model.operations.CargoHandling;

import java.awt.*;
import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * Renders box showing the cargo waiting at a station.
 */
public class StationCargoRenderer implements Painter {

    private static final int WAGON_IMAGE_HEIGHT = 10;
    private static final int SPACING = 3;
    private static final int MAX_HEIGHT = 5 * (WAGON_IMAGE_HEIGHT + SPACING);
    private static final int MAX_WIDTH = 80;

    private final UnmodifiableWorld world;
    private static final Color BACKGROUND_COLOR = new Color(0, 0, 200, 60);
    private final int wagonImageWidth;
    private final GameSession gameSession;
    private final Image[] cargoImages;

    /**
     * Creates a station box renderer instance.
     *
     * @param world the game world being queried
     * @param graphicsAssets the tile-set graphics
     * @param gameSession the client model that provides current game state
     */
    public StationCargoRenderer(UnmodifiableWorld world, GraphicsAssets graphicsAssets, GameSession gameSession) {
        this.world = world;
        this.gameSession = gameSession;

        // How wide will the wagon images be if we scale them so their height is WAGON_IMAGE_HEIGHT?
        int firstCargoId = world.getCargoAtIndex(0).getId();
        Image wagonImage = graphicsAssets.getWagonImages(firstCargoId).getSideOnImage();
        wagonImageWidth = wagonImage.getWidth(null) * WAGON_IMAGE_HEIGHT / wagonImage.getHeight(null);

        int nrOfCargoTypes = world.getCargos().size();
        cargoImages = new Image[nrOfCargoTypes];
        for (int cargoIndex = 0; cargoIndex < nrOfCargoTypes; cargoIndex++) {
            int cargoId = world.getCargoAtIndex(cargoIndex).getId();
            String wagonFilename = graphicsAssets.getWagonImages(cargoId).sideOnFileName;
            try {
                wagonImage = graphicsAssets.getScaledImage(wagonFilename, WAGON_IMAGE_HEIGHT);
            } catch (IOException e) {
                throw new IllegalArgumentException(wagonFilename);
            }
            cargoImages[cargoIndex] = wagonImage;
        }
    }

    /**
     * Performs the paint operation.
     *
     * @param g the graphics context used for drawing
     * @param newVisibleRectangle the new visible rectangle parameter
     */
    @Override
    public void paint(Graphics2D g, Rectangle newVisibleRectangle) {
        Boolean showCargoWaiting = (Boolean) gameSession.getProperties().getProperty(ModelRootProperty.SHOW_CARGO_AT_STATIONS);

        if (showCargoWaiting) {
            // We only show the station boxes for the current player.
            Player player = gameSession.getPlayer();
            for (Station station: world.getStations(player)) {
                // position of station box (below station)
                int tileSize = TileGeometry.TILE_PIXEL_SIZE;
                int positionX = station.getLocation().x() * tileSize + tileSize / 2;
                int positionY = station.getLocation().y() * tileSize + tileSize * 2;
                Rectangle r = new Rectangle(positionX, positionY, MAX_WIDTH, MAX_HEIGHT);
                if (newVisibleRectangle.intersects(r)) {
                    g.setColor(StationCargoRenderer.BACKGROUND_COLOR);
                    g.fillRect(r.x, r.y, r.width, r.height);
                    g.setColor(Color.WHITE);
                    g.setStroke(new BasicStroke(1.0f));
                    g.drawRect(r.x, r.y, r.width, r.height);

                    UnmodifiableCargoBatchBundle cargoBatchBundle = station.getCargoBatchBundle();
                    Map<CargoCategory, List<Integer>> carsLoads = CargoHandling.calculateCarLoads(world, cargoBatchBundle);
                    int i = 0;
                    for (CargoCategory cargoCategory: CargoCategory.values()) {
                        int alternateWidth = (MAX_WIDTH - 2 * SPACING) / (carsLoads.get(cargoCategory).size() + 1);
                        int xOffsetPerWagon = Math.min(wagonImageWidth, alternateWidth);

                        for (int car = 0; car < carsLoads.get(cargoCategory).size(); car++) {
                            int x = positionX + car * xOffsetPerWagon + SPACING;
                            int y = positionY + i * (WAGON_IMAGE_HEIGHT + SPACING);
                            int cargoType = carsLoads.get(cargoCategory).get(car);
                            g.drawImage(cargoImages[world.getCargoIndex(cargoType)], x, y, null);
                        }
                        i++;
                    }
                }
            }
        }
    }
}