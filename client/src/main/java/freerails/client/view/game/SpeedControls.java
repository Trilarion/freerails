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
import freerails.client.view.game.Shortcuts.Command;
import freerails.client.viewmodel.game.GameViewModel;
import freerails.model.simulation.Speed;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import org.kordamp.ikonli.Ikon;
import org.kordamp.ikonli.materialdesign2.MaterialDesignC;
import org.kordamp.ikonli.materialdesign2.MaterialDesignF;
import org.kordamp.ikonli.materialdesign2.MaterialDesignP;

import java.util.EnumMap;
import java.util.Map;

/**
 * The game speed control of the status bar: a row of fused buttons for paused, slow, moderate, and
 * fast. Their names are tooltips. The selected button follows the speed of the game; only the host may change it.
 */
final class SpeedControls {

    private final ToggleGroup group = new ToggleGroup();
    private final Map<Speed, ToggleButton> buttons = new EnumMap<>(Speed.class);
    private final GameViewModel game;
    /** The buttons touch, so that they look like one control. */
    private final HBox content = new HBox(0);

    /**
     * Creates the speed buttons.
     *
     * @param game the game, whose speed the buttons show and change
     */
    SpeedControls(GameViewModel game) {
        this.game = game;
        for (Speed speed : Speed.values()) {
            content.getChildren().add(button(speed));
        }
        content.setAlignment(Pos.CENTER_LEFT);
        // Only the host may change the speed, and only while a game is shown.
        content.disableProperty().bind(game.hostProperty().not().or(game.viewModelsProperty().isNull()));
        game.speedProperty().addListener((observable, oldValue, newValue) -> showSpeed());
        showSpeed();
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
     * Creates the button of a speed.
     *
     * @param speed the speed
     * @return the button
     */
    private ToggleButton button(Speed speed) {
        ToggleButton button = new ToggleButton();
        button.setGraphic(Icons.icon(icon(speed), Icons.STATUS_BAR_SIZE));
        String tooltipText = tooltipText(speed);
        button.setTooltip(new Tooltip(tooltipText));
        button.setAccessibleText(tooltipText);
        button.setToggleGroup(group);
        // The default theme draws these as the segments of one control: rounded only at both ends.
        button.getStyleClass().add(switch (speed) {
            case PAUSE -> "left-pill";
            case SLOW, MODERATE -> "center-pill";
            case FAST -> "right-pill";
        });
        button.setStyle("-fx-padding: 1 5 1 5;");
        // Not part of the focus cycle, and a click leaves the focus on the world view.
        button.setFocusTraversable(false);
        button.setOnAction(event -> choose(speed));
        buttons.put(speed, button);
        return button;
    }

    /**
     * Changes the speed after a click. A click on the pause button while the game is paused
     * resumes it at the speed it had before, like Ctrl+P.
     *
     * @param speed the speed of the clicked button
     */
    private void choose(Speed speed) {
        if (speed == game.speedProperty().get()) {
            if (speed == Speed.PAUSE) {
                game.togglePause();
            }
            // The click deselected the button; the speed stays until the game says otherwise.
            showSpeed();
        } else {
            game.setSpeed(speed);
        }
    }

    /**
     * Selects the button of the game's speed.
     */
    private void showSpeed() {
        Speed speed = game.speedProperty().get();
        group.selectToggle(speed == null ? null : buttons.get(speed));
    }

    /**
     * Returns the icon of a speed.
     *
     * @param speed the speed
     * @return the icon
     */
    private static Ikon icon(Speed speed) {
        return switch (speed) {
            case PAUSE -> MaterialDesignP.PAUSE;
            case SLOW -> MaterialDesignP.PLAY;
            case MODERATE -> MaterialDesignF.FAST_FORWARD;
            case FAST -> MaterialDesignC.CHEVRON_TRIPLE_RIGHT;
        };
    }

    /**
     * Returns the tooltip of a speed's button.
     *
     * @param speed the speed
     * @return the tooltip
     */
    private static String tooltipText(Speed speed) {
        return switch (speed) {
            case PAUSE -> Shortcuts.withKey(Messages.text("speed.pause"), Command.PAUSE);
            case SLOW -> Messages.text("speed.slow");
            case MODERATE -> Messages.text("speed.moderate");
            case FAST -> Messages.text("speed.fast");
        };
    }
}
