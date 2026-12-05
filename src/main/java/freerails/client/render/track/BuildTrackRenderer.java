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

package freerails.client.render.track;

import freerails.client.render.asset.TileGeometry;
import freerails.client.ModelRootProperty;
import freerails.client.render.asset.GraphicsAssets;
import freerails.client.render.map.Painter;
import freerails.client.session.GameSession;
import freerails.util.geometry.IntPoint2D;
import freerails.model.world.UnmodifiableWorld;
import freerails.model.world.TerrainTile;
import freerails.model.track.TrackPiece;

import java.awt.*;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Draws the track being build.
 */
public class BuildTrackRenderer implements Painter {

    /** Diameter, in pixels, of the dots that mark planned track and the cursor. */
    public static final int SMALL_DOT_WIDTH = 6;

    private final GameSession gameSession;
    private final GraphicsAssets graphicsAssets;

    /**
     * Creates a build track renderer instance.
     *
     * @param trackPieceViewList the track piece view list parameter
     * @param gameSession the client model that provides current game state
     */
    public BuildTrackRenderer(GraphicsAssets trackPieceViewList, GameSession gameSession) {
        this.gameSession = gameSession;
        graphicsAssets = trackPieceViewList;
    }

    /**
     * Paints the proposed track and dots to distinguish the proposed track from
     * any existing track.
     */
    @Override
    public void paint(Graphics2D g, Rectangle newVisibleRectangle) {

        if (gameSession == null) {
            return;
        }
        Object proposedTrackProperty = gameSession.getProperties().getProperty(ModelRootProperty.PROPOSED_TRACK);
        if (proposedTrackProperty == null) {
            return;
        }
        if (!(proposedTrackProperty instanceof Map<?, ?> proposedTrackValues)) {
            throw new IllegalStateException("Proposed track property is not a map.");
        }
        Map<IntPoint2D, TrackPiece> proposedTrack = new LinkedHashMap<>();

        for (Map.Entry<?, ?> entry : proposedTrackValues.entrySet()) {
            if (!(entry.getKey() instanceof IntPoint2D point)) {
                throw new IllegalStateException("Proposed track map contains a non-position key.");
            }
            if (entry.getValue() == null) {
                proposedTrack.put(point, null);
            } else if (entry.getValue() instanceof TrackPiece trackPiece) {
                proposedTrack.put(point, trackPiece);
            } else {
                throw new IllegalStateException("Proposed track map contains a non-track value.");
            }
        }

        for (Map.Entry<IntPoint2D, TrackPiece> entry : proposedTrack.entrySet()) {
            IntPoint2D point = entry.getKey();
            TrackPiece trackPiece = entry.getValue();
            if (trackPiece != null) {

                int graphicsNumber = trackPiece.getTrackGraphicID();

                int ruleNumber = trackPiece.trackType().getId();
                TrackPieceRenderer trackPieceView = graphicsAssets.getTrackPieceView(ruleNumber);
                trackPieceView.drawTrackPieceIcon(g, graphicsNumber, point, TileGeometry.TILE_SIZE);
            }
        }

        UnmodifiableWorld world = gameSession.getWorld();
        /*
         * Draw small dots for each tile whose track has changed. The dots
         * are white if track has been added or upgraded and red if it has
         * been removed.
         */
        for (IntPoint2D p : proposedTrack.keySet()) {
            IntPoint2D location = IntPoint2D.add(IntPoint2D.multiply(p, TileGeometry.TILE_SIZE), IntPoint2D.divide(IntPoint2D.subtract(TileGeometry.TILE_SIZE, SMALL_DOT_WIDTH), 2));
            TerrainTile before = world.getTile(p);
            TrackPiece trackPieceBefore = before.trackPiece();
            TrackPiece trackPiece = proposedTrack.get(p);

            boolean trackAdded = true;
            if (trackPiece == null) {
                trackAdded = false;
            } else if(trackPieceBefore != null) {
                trackAdded = trackPiece.trackConfiguration().contains(trackPieceBefore.trackConfiguration());
            }
            Color dotColor = trackAdded ? Color.WHITE : Color.RED;
            g.setColor(dotColor);
            g.fillOval(location.x(), location.y(), SMALL_DOT_WIDTH, SMALL_DOT_WIDTH);
        }
    }

}