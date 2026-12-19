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

import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Moves the keyboard focus with Tab between the world view and the content of the selected tab.
 * From the world view, Tab focuses the first control of the tab and Shift+Tab the last one.
 * Within the tab, Tab and Shift+Tab move between its controls, and past the last or first control
 * the focus returns to the world view.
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
            if (isInside(owner, world)) {
                if (!controls.isEmpty()) {
                    controls.get(backward ? controls.size() - 1 : 0).requestFocus();
                }
                event.consume();
            } else if (isInside(owner, content)) {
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
            }
        });
    }

    /**
     * Returns the controls below a node that can take the focus, in the order of the scene graph.
     * The parts of such a control, such as the scroll bars of a text area, are not counted.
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
        } else if (node instanceof Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) {
                collect(child, controls);
            }
        }
    }

    /**
     * Returns the index of the control that is or contains a node.
     *
     * @param controls the controls
     * @param node the node
     * @return the index, or -1 if no control contains the node
     */
    private static int indexOf(List<Node> controls, Node node) {
        for (int i = 0; i < controls.size(); i++) {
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
