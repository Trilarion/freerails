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
import freerails.client.viewmodel.report.RailroadChoice;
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
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/**
 * The broker tab: the overview and bonds of the player's own railroad, and below it the overview of
 * another railroad. The shares of both can be traded. It binds to the {@link BrokerViewModel} of the
 * current game.
 */
final class BrokerPanel {

    private final Label ownName = new Label();
    private final ComboBox<RailroadChoice> target = new ComboBox<>();
    private final Label noOthers = new Label(Messages.text("broker.no_others"));
    private final Button issueBond = new Button(Messages.text("broker.issue_bond"));
    private final Button repayBond = new Button(Messages.text("broker.repay_bond"));
    private final RailroadPart ownPart = new RailroadPart(issueBond, repayBond);
    private final RailroadPart targetPart = new RailroadPart();
    private final ScrollPane content;
    private final ChangeListener<RailroadFigures> ownListener = (observable, oldValue, newValue) -> showOwn(newValue);
    private final ChangeListener<RailroadFigures> targetListener =
            (observable, oldValue, newValue) -> targetPart.show(newValue, false);
    private BrokerViewModel viewModel;

    /** Creates the broker tab. */
    BrokerPanel() {
        ownName.setStyle("-fx-font-weight: bold;");
        target.setCellFactory(list -> railroadCell());
        target.setButtonCell(railroadCell());
        HBox railroad = new HBox(8, new Label(Messages.text("broker.railroad")), target);
        railroad.setAlignment(Pos.CENTER_LEFT);
        railroad.managedProperty().bind(railroad.visibleProperty());
        railroad.visibleProperty().bind(noOthers.visibleProperty().not());
        noOthers.managedProperty().bind(noOthers.visibleProperty());
        noOthers.setVisible(false);
        issueBond.setOnAction(event -> viewModel.issueBond());
        repayBond.setOnAction(event -> viewModel.repayBond());
        ownPart.buy().setOnAction(event -> viewModel.buyOwn());
        ownPart.sell().setOnAction(event -> viewModel.sellOwn());
        targetPart.buy().setOnAction(event -> viewModel.buy());
        targetPart.sell().setOnAction(event -> viewModel.sell());
        VBox parts = new VBox(8, ownName, ownPart.content(), new Separator(), railroad, noOthers,
                targetPart.content());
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
        target.setItems(viewModel.railroads());
        target.valueProperty().bindBidirectional(viewModel.targetProperty());
        noOthers.visibleProperty().bind(viewModel.noOthersProperty());
        issueBond.disableProperty().bind(viewModel.canIssueBondProperty().not());
        repayBond.disableProperty().bind(viewModel.canRepayBondProperty().not());
        ownPart.buy().disableProperty().bind(viewModel.canBuyOwnProperty().not());
        ownPart.sell().disableProperty().bind(viewModel.canSellOwnProperty().not());
        targetPart.buy().disableProperty().bind(viewModel.canBuyProperty().not());
        targetPart.sell().disableProperty().bind(viewModel.canSellProperty().not());
        viewModel.ownProperty().addListener(ownListener);
        viewModel.targetFiguresProperty().addListener(targetListener);
        showOwn(viewModel.ownProperty().get());
        targetPart.show(viewModel.targetFiguresProperty().get(), false);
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
        noOthers.visibleProperty().unbind();
        noOthers.setVisible(false);
        viewModel.ownProperty().removeListener(ownListener);
        viewModel.targetFiguresProperty().removeListener(targetListener);
        showOwn(null);
        targetPart.show(null, false);
        viewModel = null;
    }

    /**
     * Shows the player's own railroad.
     *
     * @param figures the figures, or {@code null} if they are not read yet
     */
    private void showOwn(RailroadFigures figures) {
        ownName.setText(figures == null ? "" : figures.name());
        ownPart.show(figures, true);
    }

    /**
     * Creates a cell that shows a railroad.
     *
     * @return the cell
     */
    private static ListCell<RailroadChoice> railroadCell() {
        return new ListCell<>() {
            @Override
            protected void updateItem(RailroadChoice railroad, boolean empty) {
                super.updateItem(railroad, empty);
                setText(empty || railroad == null ? null : railroad.label());
            }
        };
    }
}
