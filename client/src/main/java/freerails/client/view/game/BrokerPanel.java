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

import freerails.client.viewmodel.report.BrokerViewModel;
import freerails.client.viewmodel.report.RailroadFigures;
import freerails.model.player.Player;
import javafx.beans.value.ChangeListener;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/**
 * The broker tab: the figures and bonds of the player's own railroad, and below them the figures
 * and shareholders of a selected railroad, whose shares can be traded. It binds to the
 * {@link BrokerViewModel} of the current game.
 */
final class BrokerPanel {

    private final VBox ownFigures = new VBox();
    private final VBox targetFigures = new VBox();
    private final ComboBox<Player> target = new ComboBox<>();
    private final Button issueBond = new Button("Issue bond");
    private final Button repayBond = new Button("Repay bond");
    private final Button buy = new Button(BrokerViewModel.buyText());
    private final Button sell = new Button(BrokerViewModel.sellText());
    private final ScrollPane content;
    private final ChangeListener<RailroadFigures> ownListener = (observable, oldValue, newValue) -> showOwn(newValue);
    private final ChangeListener<RailroadFigures> targetListener =
            (observable, oldValue, newValue) -> showTarget(newValue);
    private BrokerViewModel viewModel;

    /** Creates the broker tab. */
    BrokerPanel() {
        target.setCellFactory(list -> playerCell());
        target.setButtonCell(playerCell());
        HBox railroad = new HBox(8, new Label("Railroad:"), target);
        railroad.setAlignment(Pos.CENTER_LEFT);
        issueBond.setOnAction(event -> viewModel.issueBond());
        repayBond.setOnAction(event -> viewModel.repayBond());
        buy.setOnAction(event -> viewModel.buy());
        sell.setOnAction(event -> viewModel.sell());
        VBox parts = new VBox(8, ownFigures, new HBox(8, issueBond, repayBond), new Separator(),
                railroad, targetFigures, new HBox(8, buy, sell));
        parts.setPadding(new Insets(8));
        content = new ScrollPane(parts);
        content.setFitToWidth(true);
        content.setStyle("-fx-background-color: transparent;");
        content.setDisable(true);
    }

    /**
     * Returns the content of the tab.
     *
     * @return the content
     */
    Node content() {
        return content;
    }

    /**
     * Binds the tab to the broker of a new game.
     *
     * @param newViewModel the broker
     */
    void bind(BrokerViewModel newViewModel) {
        unbind();
        viewModel = newViewModel;
        target.setItems(viewModel.players());
        target.valueProperty().bindBidirectional(viewModel.targetProperty());
        issueBond.disableProperty().bind(viewModel.canIssueBondProperty().not());
        repayBond.disableProperty().bind(viewModel.canRepayBondProperty().not());
        buy.disableProperty().bind(viewModel.canBuyProperty().not());
        sell.disableProperty().bind(viewModel.canSellProperty().not());
        viewModel.ownProperty().addListener(ownListener);
        viewModel.targetFiguresProperty().addListener(targetListener);
        showOwn(viewModel.ownProperty().get());
        showTarget(viewModel.targetFiguresProperty().get());
        content.setDisable(false);
    }

    /** Empties the tab when there is no game to show. */
    void unbind() {
        content.setDisable(true);
        if (viewModel == null) {
            return;
        }
        target.valueProperty().unbindBidirectional(viewModel.targetProperty());
        target.setItems(FXCollections.observableArrayList());
        target.setValue(null);
        viewModel.ownProperty().removeListener(ownListener);
        viewModel.targetFiguresProperty().removeListener(targetListener);
        showOwn(null);
        showTarget(null);
        viewModel = null;
    }

    /**
     * Shows the player's own railroad.
     *
     * @param figures the figures, or {@code null} if they are not read yet
     */
    private void showOwn(RailroadFigures figures) {
        if (figures == null) {
            ownFigures.getChildren().clear();
            return;
        }
        GridPane table = FigureTable.create(1);
        FigureTable.addRow(table, true, figures.name(), "");
        addFinances(table, figures);
        FigureTable.addRow(table, false, "Outstanding bonds", Integer.toString(figures.bonds()));
        ownFigures.getChildren().setAll(table);
    }

    /**
     * Shows the selected railroad.
     *
     * @param figures the figures, or {@code null} if they are not read yet
     */
    private void showTarget(RailroadFigures figures) {
        if (figures == null) {
            targetFigures.getChildren().clear();
            return;
        }
        GridPane table = FigureTable.create(1);
        addFinances(table, figures);
        FigureTable.addRow(table, false, "Price per share", figures.sharePrice());
        FigureTable.addRow(table, true, "Shareholders", "Shares");
        for (RailroadFigures.Holding holding : figures.holdings()) {
            FigureTable.addRow(table, false, holding.owner(), holding.shares());
        }
        targetFigures.getChildren().setAll(table);
    }

    private static void addFinances(GridPane table, RailroadFigures figures) {
        FigureTable.addRow(table, false, "Net worth", figures.netWorth());
        FigureTable.addRow(table, false, "Cash", figures.cash());
        FigureTable.addRow(table, false, "Loans", figures.loans());
    }

    /**
     * Creates a cell that shows a railroad's player name.
     *
     * @return the cell
     */
    private static ListCell<Player> playerCell() {
        return new ListCell<>() {
            @Override
            protected void updateItem(Player player, boolean empty) {
                super.updateItem(player, empty);
                setText(empty || player == null ? null : player.getName());
            }
        };
    }
}
