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

import freerails.client.render.SideOnImages;
import freerails.client.service.game.TrainConsist;
import javafx.scene.Node;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.HBox;

import java.util.HashMap;
import java.util.Map;

/**
 * Draws a train as the side-on pictures of its engine and wagons in a row, the same in the train
 * report and in the train list. Confined to the user interface thread.
 */
public final class ConsistView {

    private final SideOnImages images;
    private final Map<Integer, Image> engines = new HashMap<>();
    private final Map<Integer, Image> wagons = new HashMap<>();

    /**
     * Creates the pictures of a game.
     *
     * @param images the side-on pictures, or {@code null} if the game has none
     */
    public ConsistView(SideOnImages images) {
        this.images = images;
    }

    /**
     * Returns the picture of a train: its engine, then its wagons.
     *
     * @param consist the engine and wagons
     * @param height the height of the picture in pixels
     * @return the picture, empty if there are no pictures
     */
    public Node picture(TrainConsist consist, double height) {
        HBox row = new HBox();
        if (images == null || consist == null) {
            return row;
        }
        row.getChildren().add(view(engines.computeIfAbsent(consist.engineId(), id -> image(images.engine(id))), height));
        for (int cargo : consist.wagons()) {
            row.getChildren().add(view(wagons.computeIfAbsent(cargo, id -> image(images.wagon(id))), height));
        }
        return row;
    }

    /**
     * Shows an image at a height, keeping its proportions.
     *
     * @param image the image
     * @param height the height
     * @return the view
     */
    private static ImageView view(Image image, double height) {
        ImageView view = new ImageView(image);
        view.setFitHeight(height);
        view.setPreserveRatio(true);
        view.setSmooth(true);
        return view;
    }

    /**
     * Turns pixels into an image.
     *
     * @param pixels the pixels
     * @return the image
     */
    private static Image image(SideOnImages.Pixels pixels) {
        WritableImage image = new WritableImage(pixels.width(), pixels.height());
        image.getPixelWriter().setPixels(0, 0, pixels.width(), pixels.height(), PixelFormat.getIntArgbInstance(),
                pixels.argb(), 0, pixels.width());
        return image;
    }
}
