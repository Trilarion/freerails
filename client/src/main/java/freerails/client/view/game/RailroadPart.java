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
import freerails.client.viewmodel.report.BrokerViewModel;
import freerails.client.viewmodel.report.RailroadFigures;
import freerails.client.viewmodel.report.RailroadFigures.Holding;
import freerails.client.viewmodel.report.RailroadFigures.President;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;

/**
 * The overview of one railroad on the broker tab: the portrait of its president, its finances, and
 * its shareholders with the buttons that trade its shares.
 */
final class RailroadPart {

    private final HBox overview = new HBox(12);
    private final GridPane holdings = FigureTable.create(1);
    private final Button buy = tradeButton(Messages.text("broker.buy"), BrokerViewModel.buyText());
    private final Button sell = tradeButton(Messages.text("broker.sell"), BrokerViewModel.sellText());
    private final HBox trade = new HBox(4, buy, sell);
    private final VBox content;
    /** The labels of the holdings that are shown, owner and shares. */
    private final List<Label[]> rows = new ArrayList<>();
    /** The row with the buttons, or -1. */
    private int tradeRow = -1;
    private President president;
    private Node portrait;

    /**
     * Creates the part, which is hidden until there are figures.
     *
     * @param actions controls between the finances and the shareholders
     */
    RailroadPart(Node... actions) {
        Label heading = new Label(BrokerViewModel.sharesHeading());
        heading.setStyle("-fx-font-weight: bold;");
        trade.setAlignment(Pos.CENTER_RIGHT);
        content = new VBox(8, overview);
        if (actions.length > 0) {
            content.getChildren().add(new HBox(8, actions));
        }
        content.getChildren().addAll(heading, holdings);
        content.managedProperty().bind(content.visibleProperty());
        content.setVisible(false);
    }

    private static Button tradeButton(String text, String description) {
        Button button = new Button(text);
        button.setTooltip(new Tooltip(description));
        button.setAccessibleText(description);
        button.setStyle("-fx-padding: 2 8 2 8;");
        return button;
    }

    /**
     * Returns the content.
     *
     * @return the content
     */
    Node content() {
        return content;
    }

    /**
     * Returns the button that buys shares.
     *
     * @return the button
     */
    Button buy() {
        return buy;
    }

    /**
     * Returns the button that sells shares.
     *
     * @return the button
     */
    Button sell() {
        return sell;
    }

    /**
     * Shows a railroad.
     *
     * @param figures the figures, or {@code null} to hide the part
     * @param showBonds whether the number of bonds is shown
     */
    void show(RailroadFigures figures, boolean showBonds) {
        content.setVisible(figures != null);
        if (figures == null) {
            return;
        }
        if (!figures.president().equals(president)) {
            president = figures.president();
            portrait = Portrait.of(president);
        }
        GridPane finances = FigureTable.create(1);
        FigureTable.addRow(finances, false, Messages.text("broker.net_worth"), figures.netWorth());
        FigureTable.addRow(finances, false, Messages.text("broker.cash"), figures.cash());
        FigureTable.addRow(finances, false, Messages.text("broker.loans"), figures.loans());
        if (showBonds) {
            FigureTable.addRow(finances, false, Messages.text("broker.bonds"), Integer.toString(figures.bonds()));
        }
        FigureTable.addRow(finances, false, Messages.text("broker.share_price"), figures.sharePrice());
        HBox.setHgrow(finances, Priority.ALWAYS);
        overview.getChildren().setAll(portrait, finances);
        showHoldings(figures.holdings());
    }

    /**
     * Shows the shareholders. The rows only change when there are other shareholders, because
     * moving the buttons would take the focus from them and lose a click that has begun.
     *
     * @param shown the holdings
     */
    private void showHoldings(List<Holding> shown) {
        int newTradeRow = -1;
        for (int i = 0; i < shown.size(); i++) {
            if (shown.get(i).tradable()) {
                newTradeRow = i;
            }
        }
        if (shown.size() != rows.size() || newTradeRow != tradeRow) {
            Button focused = buy.isFocused() ? buy : sell.isFocused() ? sell : null;
            holdings.getChildren().clear();
            rows.clear();
            tradeRow = newTradeRow;
            for (int i = 0; i < shown.size(); i++) {
                rows.add(FigureTable.addRow(holdings, false, "", ""));
            }
            if (tradeRow >= 0) {
                holdings.add(trade, 2, tradeRow);
            }
            if (focused != null) {
                focused.requestFocus();
            }
        }
        for (int i = 0; i < shown.size(); i++) {
            rows.get(i)[0].setText(shown.get(i).owner());
            rows.get(i)[1].setText(shown.get(i).shares());
        }
    }
}
