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

import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.ComboBoxBase;
import javafx.scene.control.TabPane;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Moves the keyboard focus with Tab between the world view and the content of the selected tab.
 * From the world view, Tab focuses the first control of the tab and Shift+Tab the last one.
 * Within the tab, Tab and Shift+Tab move between its controls, and past the last or first control
 * the focus returns to the world view. A focus owner in neither place, such as a tab header,
 * counts as the world view.
 * <p>
 * Content set up with {@link #returnAfterClick} gives the focus back to the world view after the
 * mouse used one of its controls, so that the keys keep working on the map.
 */
final class FocusCycle {

    private FocusCycle() {
    }

    /**
     * Installs the focus cycle in a scene.
     *
     * @param scene the scene of the game window
     * @param worldView returns the world view, or null when no game is shown
     * @param tabContent returns the content of the selected tab
     */
    static void install(Scene scene, Supplier<Node> worldView, Supplier<Node> tabContent) {
        scene.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (event.getCode() != KeyCode.TAB || event.isControlDown() || event.isAltDown()
                    || event.isMetaDown()) {
                return;
            }
            Node world = worldView.get();
            Node content = tabContent.get();
            Node owner = scene.getFocusOwner();
            if (world == null || content == null || owner == null) {
                return;
            }
            boolean backward = event.isShiftDown();
            List<Node> controls = controls(content);
            if (!isInside(owner, content)) {
                // The world view, or a node outside the cycle such as a tab header.
                if (controls.isEmpty()) {
                    world.requestFocus();
                } else {
                    controls.get(backward ? controls.size() - 1 : 0).requestFocus();
                }
                event.consume();
                return;
            }
            int index = indexOf(controls, owner);
            if (index < 0) {
                return;
            }
            int next = index + (backward ? -1 : 1);
            if (next < 0 || next >= controls.size()) {
                world.requestFocus();
            } else {
                controls.get(next).requestFocus();
            }
            event.consume();
        });
    }

    /**
     * Gives the focus back to the world view whenever the mouse has used a control of some content:
     * after a mouse button is released over it, and after the popup of a combo box that the mouse
     * opened closes. Controls reached with the keyboard keep the focus.
     *
     * @param content the content, whose combo boxes must not change later
     * @param worldView returns the world view, or null when no game is shown
     */
    static void returnAfterClick(Node content, Supplier<Node> worldView) {
        boolean[] usedByMouse = {false};
        content.addEventFilter(MouseEvent.MOUSE_PRESSED, event -> usedByMouse[0] = true);
        content.addEventFilter(KeyEvent.KEY_PRESSED, event -> usedByMouse[0] = false);
        // Later, so that the control has handled the event first.
        Runnable returnFocus = () -> Platform.runLater(() -> {
            Node world = worldView.get();
            Scene scene = content.getScene();
            Node owner = scene == null ? null : scene.getFocusOwner();
            if (world == null || owner == null || !isInside(owner, content)) {
                return;
            }
            // A combo box keeps the focus while its popup is open; it opens when the mouse is released.
            if (owner instanceof ComboBoxBase<?> comboBox && comboBox.isShowing()) {
                return;
            }
            world.requestFocus();
        });
        content.addEventFilter(MouseEvent.MOUSE_RELEASED, event -> returnFocus.run());
        // An item of the popup is chosen in another window, whose events the content does not see.
        for (ComboBoxBase<?> comboBox : comboBoxes(content)) {
            comboBox.addEventHandler(ComboBoxBase.ON_HIDDEN, event -> {
                if (usedByMouse[0]) {
                    returnFocus.run();
                }
            });
        }
    }

    /**
     * Returns the combo boxes below a node.
     *
     * @param root the node
     * @return the combo boxes
     */
    private static List<ComboBoxBase<?>> comboBoxes(Node root) {
        List<ComboBoxBase<?>> comboBoxes = new ArrayList<>();
        if (root instanceof ComboBoxBase<?> comboBox) {
            comboBoxes.add(comboBox);
        } else if (root instanceof Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) {
                comboBoxes.addAll(comboBoxes(child));
            }
        }
        return comboBoxes;
    }

    /**
     * Returns the controls below a node that can take the focus, in the order of the scene graph.
     * The parts of such a control, such as the scroll bars of a text area, are not counted, but
     * those of a tab pane are: they are the controls of its selected tab.
     *
     * @param root the node
     * @return the controls
     */
    private static List<Node> controls(Node root) {
        List<Node> controls = new ArrayList<>();
        collect(root, controls);
        return controls;
    }

    private static void collect(Node node, List<Node> controls) {
        if (!node.isVisible() || node.isDisabled()) {
            return;
        }
        if (node.isFocusTraversable()) {
            controls.add(node);
        }
        if ((!node.isFocusTraversable() || node instanceof TabPane) && node instanceof Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) {
                collect(child, controls);
            }
        }
    }

    /**
     * Returns the index of the innermost control that is or contains a node.
     *
     * @param controls the controls
     * @param node the node
     * @return the index, or -1 if no control contains the node
     */
    private static int indexOf(List<Node> controls, Node node) {
        // A tab pane comes before the controls in it.
        for (int i = controls.size() - 1; i >= 0; i--) {
            if (isInside(node, controls.get(i))) {
                return i;
            }
        }
        return -1;
    }

    /**
     * Returns whether a node is another node or lies below it.
     *
     * @param node the node
     * @param ancestor the other node
     * @return whether the node is inside
     */
    private static boolean isInside(Node node, Node ancestor) {
        for (Node each = node; each != null; each = each.getParent()) {
            if (each == ancestor) {
                return true;
            }
        }
        return false;
    }
}
