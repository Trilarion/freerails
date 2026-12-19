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

import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import org.kordamp.ikonli.Ikon;
import org.kordamp.ikonli.javafx.FontIcon;

import java.util.Objects;

/**
 * Loads the icons of the game window. Icons of the user interface come from the Material Design
 * Icons of Ikonli; only icons that show something of the game, such as a kind of track, are images.
 */
final class Icons {

    /** The size of the icons of the build tab's buttons. */
    static final int BUTTON_SIZE = 24;

    /** The size of the icons in the status bar. */
    static final int STATUS_BAR_SIZE = 14;

    /** The classpath folder of the icons. */
    private static final String ICONS_PATH = "/freerails/client/graphics/icons/";

    private Icons() {
    }

    /**
     * Loads an icon.
     *
     * @param iconName the icon's file name
     * @return the icon, 28 pixels in size
     * @throws NullPointerException if the icon does not exist
     */
    static ImageView icon(String iconName) {
        String resource = ICONS_PATH + iconName;
        var imageUrl = Objects.requireNonNull(Icons.class.getResource(resource), "Missing gameplay icon: " + resource);
        ImageView imageView = new ImageView(new Image(imageUrl.toExternalForm()));
        imageView.setFitWidth(28);
        imageView.setFitHeight(28);
        imageView.setPreserveRatio(true);
        return imageView;
    }

    /**
     * Creates an icon of an icon font.
     *
     * @param ikon the icon, such as {@code MaterialDesignP.PAUSE}
     * @param size the size in pixels
     * @return the icon
     */
    static FontIcon icon(Ikon ikon, int size) {
        return FontIcon.of(ikon, size);
    }
}
