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

package freerails.client.view.dialog;

import freerails.client.viewmodel.report.BrokerViewModel;
import freerails.model.player.Player;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.web.WebView;
import javafx.stage.Stage;

/**
 * The broker dialog: the railroads' reports, and trading shares and bonds.
 */
public final class BrokerDialog {

    private BrokerDialog() {
    }

    /**
     * Shows the broker.
     *
     * @param owner the game window
     * @param viewModel the broker
     */
    public static void show(Stage owner, BrokerViewModel viewModel) {
        WebView brokerView = new WebView();
        brokerView.setPrefSize(560, 260);
        viewModel.htmlProperty().addListener((observable, oldValue, newValue) -> brokerView.getEngine().loadContent(newValue));
        brokerView.getEngine().loadContent(viewModel.htmlProperty().get());
        Label summary = new Label();
        summary.textProperty().bind(viewModel.summaryProperty());
        ComboBox<Player> targetPlayer = new ComboBox<>(viewModel.players());
        targetPlayer.setCellFactory(list -> playerCell());
        targetPlayer.setButtonCell(playerCell());
        targetPlayer.valueProperty().bindBidirectional(viewModel.targetProperty());

        Button buy = new Button(viewModel.buyText());
        Button sell = new Button(viewModel.sellText());
        Button issueBond = new Button("Issue bond");
        Button repayBond = new Button("Repay bond");
        buy.disableProperty().bind(viewModel.canBuyProperty().not());
        sell.disableProperty().bind(viewModel.canSellProperty().not());
        issueBond.disableProperty().bind(viewModel.canIssueBondProperty().not());
        repayBond.disableProperty().bind(viewModel.canRepayBondProperty().not());
        buy.setOnAction(event -> viewModel.buy());
        sell.setOnAction(event -> viewModel.sell());
        issueBond.setOnAction(event -> viewModel.issueBond());
        repayBond.setOnAction(event -> viewModel.repayBond());
        viewModel.refresh();

        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.initOwner(owner);
        dialog.setTitle("Broker");
        dialog.setHeaderText("Manage company finances and shares");
        dialog.getDialogPane().setContent(new VBox(10, brokerView, summary, targetPlayer,
                new HBox(8, buy, sell), new HBox(8, issueBond, repayBond)));
        dialog.getDialogPane().setPrefSize(620, 480);
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        dialog.showAndWait();
        targetPlayer.valueProperty().unbindBidirectional(viewModel.targetProperty());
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
