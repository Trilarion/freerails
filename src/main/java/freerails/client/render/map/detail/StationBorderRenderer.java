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
import freerails.client.ClientProperties;
import freerails.client.ModelRootProperty;
import freerails.model.player.Player;
import freerails.model.station.Station;
import freerails.model.world.TerrainTile;
import freerails.model.world.UnmodifiableWorld;
import freerails.util.geometry.IntPoint2D;

import java.awt.*;
import java.awt.geom.RoundRectangle2D;

/**
 * Renders the spheres of influence of all stations on the game map. Station names are shown
 * by the JavaFX map view.
 */
public class StationBorderRenderer {

    private static final float[] dash1 = {5.0f};
    private static final Stroke dashed = new BasicStroke(1.0f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10.0f, dash1, 0.0f);
    private final UnmodifiableWorld world;
    private final ClientProperties properties;

    /**
     * Creates a station border renderer.
     *
     * @param world the game world being queried
     * @param properties the client properties
     */
    public StationBorderRenderer(UnmodifiableWorld world, ClientProperties properties) {
        this.world = world;
        this.properties = properties;
    }

    /**
     * Paints the visible station influence borders if they are switched on.
     *
     * @param g the graphics context used for drawing
     * @param newVisibleRectangle the visible area to render, or {@code null} for all of the map
     */
    public void paintStationBorders(Graphics2D g, Rectangle newVisibleRectangle) {
        if (!Boolean.TRUE.equals(properties.getProperty(ModelRootProperty.SHOW_STATION_BORDERS))) {
            return;
        }
        int tileSize = TileGeometry.TILE_PIXEL_SIZE;
        for (Player player: world.getPlayers()) {
            for (Station station: world.getStations(player)) {
                IntPoint2D location = station.getLocation();
                IntPoint2D displayLocation = TileGeometry.tileOrigin(location);
                Rectangle stationBox = new Rectangle(displayLocation.x() - tileSize * 3, displayLocation.y() - tileSize * 3, tileSize * 7, tileSize * 7);
                if (newVisibleRectangle != null && !newVisibleRectangle.intersects(stationBox)) {
                    continue; // station box not visible
                }
                TerrainTile tile = world.getTile(location);
                int radius = tile.trackPiece().trackType().getStationRadius();
                int diameterInPixels = (radius * 2 + 1) * tileSize;
                int radiusX = (location.x() - radius) * tileSize;
                int radiusY = (location.y() - radius) * tileSize;
                g.setColor(Color.WHITE);
                g.setStroke(dashed);
                g.draw(new RoundRectangle2D.Double(radiusX, radiusY, diameterInPixels, diameterInPixels, 10, 10));
            }
        }
    }
}
