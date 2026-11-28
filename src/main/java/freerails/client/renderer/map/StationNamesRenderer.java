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

package freerails.client.renderer.map;

import freerails.client.ModelRootProperty;
import freerails.client.util.Painter;
import freerails.client.ClientProperties;
import freerails.util.geometry.IntPoint2D;
import freerails.client.ClientConstants;
import freerails.model.player.Player;
import freerails.model.operations.station.Station;
import freerails.model.terrain.TerrainTile;
import freerails.model.world.UnmodifiableWorld;

import java.awt.*;
import java.awt.font.TextLayout;
import java.awt.geom.RoundRectangle2D;

/**
 * Class to render the station names and spheres of influence on the game map.
 * Names are retrieved from the KEY.Stations object. Updated to also show station sphere of influence.
 */
public class StationNamesRenderer implements Painter {

    private static final float[] dash1 = {5.0f};
    private static final Stroke dashed = new BasicStroke(1.0f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10.0f, dash1, 0.0f);
    private final UnmodifiableWorld world;
    private final ClientProperties properties;
    private final int fontSize = 10;
    private final Color bgColor = Color.BLACK;
    private final Color textColor = Color.WHITE;
    private final Font font = new Font("Arial", Font.PLAIN, fontSize);

    /**
     * Creates a station names renderer instance.
     *
     * @param world the game world being queried
     * @param properties the client properties
     */
    public StationNamesRenderer(UnmodifiableWorld world, ClientProperties properties) {
        this.world = world;
        this.properties = properties;
    }

    /**
     * Performs the paint operation.
     *
     * @param g the graphics context used for drawing
     * @param newVisibleRectangle the new visible rectangle parameter
     */
    @Override
    public void paint(Graphics2D g, Rectangle newVisibleRectangle) {
        paintStationNamesAndBorders(g, newVisibleRectangle, true);
    }

    /**
     * Paints station influence borders without rasterizing station names.
     *
     * @param g the graphics context used for drawing
     * @param newVisibleRectangle the visible area to render
     */
    public void paintStationBorders(Graphics2D g, Rectangle newVisibleRectangle) {
        paintStationNamesAndBorders(g, newVisibleRectangle, false);
    }

    /**
     * Paints visible station borders and optionally their Java2D labels.
     *
     * @param g the graphics context used for drawing
     * @param newVisibleRectangle the visible area to render
     * @param drawNames whether to draw station names
     */
    private void paintStationNamesAndBorders(
            Graphics2D g, Rectangle newVisibleRectangle, boolean drawNames) {
        Boolean showStationBorders = (Boolean) properties.getProperty(ModelRootProperty.SHOW_STATION_BORDERS);
        Boolean showStationNames = drawNames
                ? (Boolean) properties.getProperty(ModelRootProperty.SHOW_STATION_NAMES)
                : Boolean.FALSE;
        if (!Boolean.TRUE.equals(showStationBorders) && !Boolean.TRUE.equals(showStationNames)) {
            return;
        }

        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);

        // for all players
        for (Player player: world.getPlayers()) {
            // draw station names onto map

            // for all stations of this player
            for (Station station: world.getStations(player)) {
                IntPoint2D location = station.getLocation();
                IntPoint2D displayLocation = MapCoordinateAdapter.tileOrigin(location);
                int tileSize = ClientConstants.TILE_PIXEL_SIZE;
                Rectangle stationBox = new Rectangle(displayLocation.x() - tileSize * 3, displayLocation.y() - tileSize * 3, tileSize * 7, tileSize * 7);
                if (newVisibleRectangle != null && !newVisibleRectangle.intersects(stationBox)) {
                    continue; // station box not visible
                }
                // First draw station sphere of influence
                if (showStationBorders) {
                    TerrainTile tile = world.getTile(location);
                    int radius = tile.trackPiece().trackType().getStationRadius();
                    int diameterInPixels = (radius * 2 + 1) * tileSize;
                    int radiusX = (location.x() - radius) * tileSize;
                    int radiusY = (location.y() - radius) * tileSize;
                    g.setColor(Color.WHITE);
                    g.setStroke(dashed);
                    g.draw(new RoundRectangle2D.Double(radiusX, radiusY, diameterInPixels, diameterInPixels, 10, 10));
                }

                // Then draw the station name.
                if (Boolean.TRUE.equals(showStationNames)) {
                    String stationName = station.getStationName();

                    int positionX = displayLocation.x() + tileSize / 2;
                    int positionY = displayLocation.y() + tileSize;

                    TextLayout layout = new TextLayout(stationName, font, g.getFontRenderContext());
                    float visibleAdvance = layout.getVisibleAdvance();

                    int rectWidth = (int) (visibleAdvance * 1.2);
                    int rectHeight = (int) (fontSize * 1.5);
                    int rectX = positionX - rectWidth / 2;

                    g.setColor(bgColor);
                    g.fillRect(rectX, positionY, rectWidth, rectHeight);

                    float textX = positionX - visibleAdvance / 2;
                    float textY = positionY + fontSize + 1;

                    g.setColor(textColor);
                    layout.draw(g, textX, textY);

                    g.setStroke(new BasicStroke(1.0f));
                    // draw a border 1 pixel inside the edges of the rectangle
                    g.draw(new Rectangle(rectX + 1, positionY + 1, rectWidth - 3, rectHeight - 3));
                }
            }
        }
    }
}