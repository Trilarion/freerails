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

package freerails.client.view.game;

import freerails.client.i18n.Messages;
import freerails.client.viewmodel.report.RailroadFigures.President;
import javafx.geometry.VPos;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Ellipse;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;
import javafx.scene.text.TextAlignment;

/**
 * Draws the portrait of a railroad's president: an oval frame with a silhouette and the
 * initials. The background depends on the player.
 */
final class Portrait {

    private static final double RADIUS_X = 34;
    private static final double RADIUS_Y = 43;
    private static final Color FRAME = Color.web("#8a6d3b");
    private static final Color SILHOUETTE = Color.web("#2b2b2b");
    /** The backgrounds, light enough for the silhouette. */
    private static final Color[] BACKGROUNDS = {Color.web("#e3c98f"), Color.web("#a9c5dd"), Color.web("#b5cfa3"),
            Color.web("#dfaea0"), Color.web("#c6b3dc"), Color.web("#9fd0c8"), Color.web("#d9d3c7"), Color.web("#e0a9c4")};

    private Portrait() {
    }

    /**
     * Draws a portrait.
     *
     * @param president the president
     * @return the portrait
     */
    static Node of(President president) {
        Ellipse background = new Ellipse(RADIUS_X, RADIUS_Y);
        background.setFill(BACKGROUNDS[Math.floorMod(president.playerId(), BACKGROUNDS.length)]);

        Circle head = new Circle(0, -12, 14, SILHOUETTE);
        Ellipse shoulders = new Ellipse(0, 38, 30, 32);
        shoulders.setFill(SILHOUETTE);
        Group silhouette = new Group(head, shoulders);
        silhouette.setClip(new Ellipse(RADIUS_X, RADIUS_Y));

        Text initials = new Text(president.initials());
        initials.setFont(Font.font("System", FontWeight.BOLD, 16));
        initials.setFill(Color.WHITE);
        initials.setTextOrigin(VPos.CENTER);
        initials.setTextAlignment(TextAlignment.CENTER);
        initials.setX(-initials.getLayoutBounds().getWidth() / 2);
        initials.setY(23);

        Ellipse frame = new Ellipse(RADIUS_X, RADIUS_Y);
        frame.setFill(null);
        frame.setStroke(FRAME);
        frame.setStrokeWidth(3);

        Group portrait = new Group(background, silhouette, initials, frame);
        portrait.setAccessibleText(Messages.text("broker.portrait", president.name()));
        return portrait;
    }
}
