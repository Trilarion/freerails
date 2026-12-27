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
import freerails.client.render.asset.ZoomLevel;
import javafx.beans.value.ObservableValue;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import org.kordamp.ikonli.Ikon;
import org.kordamp.ikonli.materialdesign2.MaterialDesignM;

import java.util.function.IntConsumer;

/**
 * The zoom control of the status bar: two fused buttons that zoom the map out and in by one level.
 * A button is disabled when the map cannot zoom further its way, and both are while no game is shown.
 */
final class ZoomControls {

    private final Button zoomOut = button(MaterialDesignM.MAGNIFY_MINUS_OUTLINE, Messages.text("zoom.out"),
            "left-pill");
    private final Button zoomIn = button(MaterialDesignM.MAGNIFY_PLUS_OUTLINE, Messages.text("zoom.in"), "right-pill");
    /** The buttons touch, so that they look like one control. */
    private final HBox content = new HBox(0, zoomOut, zoomIn);

    /**
     * Creates the zoom buttons, disabled until they are bound to a map.
     */
    ZoomControls() {
        content.setAlignment(Pos.CENTER_LEFT);
        unbind();
    }

    /**
     * Returns the buttons.
     *
     * @return the buttons in a row
     */
    Node content() {
        return content;
    }

    /**
     * Binds the buttons to the map of a game.
     *
     * @param level the zoom level of the map
     * @param zoom zooms the map by one level: in for 1, out for -1
     */
    void bind(ObservableValue<ZoomLevel> level, IntConsumer zoom) {
        zoomOut.disableProperty().bind(level.map(current -> current.out() == current));
        zoomIn.disableProperty().bind(level.map(current -> current.in() == current));
        zoomOut.setOnAction(event -> zoom.accept(-1));
        zoomIn.setOnAction(event -> zoom.accept(1));
    }

    /**
     * Disables the buttons and lets go of the map.
     */
    void unbind() {
        for (Button button : new Button[]{zoomOut, zoomIn}) {
            button.disableProperty().unbind();
            button.setDisable(true);
            button.setOnAction(null);
        }
    }

    /**
     * Creates a button.
     *
     * @param icon the icon
     * @param tooltipText the tooltip
     * @param styleClass the segment of the fused control that the button is
     * @return the button
     */
    private static Button button(Ikon icon, String tooltipText, String styleClass) {
        Button button = new Button();
        button.setGraphic(Icons.icon(icon, Icons.STATUS_BAR_SIZE));
        button.setTooltip(new Tooltip(tooltipText));
        button.setAccessibleText(tooltipText);
        button.getStyleClass().add(styleClass);
        button.setStyle("-fx-padding: 1 5 1 5;");
        // Not part of the focus cycle, and a click leaves the focus on the world view.
        button.setFocusTraversable(false);
        return button;
    }
}
