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

/*
 * BrokerScreenGenerator.java
 *
 */

package freerails.client.view;

import freerails.model.finance.reporting.BrokerReport;
import freerails.model.player.Player;
import freerails.model.world.UnmodifiableWorld;

import java.text.DecimalFormat;
import java.util.List;
import java.util.Map;

/**
 * Fills the broker screen template with a railroad's {@link BrokerReport}.
 */
public class BrokerScreenGenerator {

    private static final DecimalFormat DC = new DecimalFormat("#,###");
    private final Map<String, String> templateValues;

    /**
     * Creates broker-screen values for the specified player.
     *
     * @param world the game world
     * @param player the player whose financial details are shown
     */
    public BrokerScreenGenerator(UnmodifiableWorld world, Player player) {
        BrokerReport report = BrokerReport.create(world, player);
        int playerIndex = world.getPlayerIndex(player.getId());

        StringBuilder otherRRsStakes = new StringBuilder();
        List<Integer> stockInThisRRs = report.stockHeldInThisRailroad();
        for (int i = 0; i < stockInThisRRs.size(); i++) {
            if (i != playerIndex && stockInThisRRs.get(i) > 0) {
                otherRRsStakes.append("<tr> ");
                otherRRsStakes.append("<td> </td>");
                otherRRsStakes.append("<td> </td>");
                otherRRsStakes.append("<td>").append(world.getPlayer(i).getName()).append("</td>");
                otherRRsStakes.append("<td>").append(DC.format(stockInThisRRs.get(i))).append("</td>");
                otherRRsStakes.append("</tr>");
            }
        }

        templateValues = Map.of(
                "playername", player.getName(),
                "netWorth", report.netWorth().toString(),
                "pricePerShare", report.pricePerShare().toString(),
                "cash", report.cash().toString(),
                "publicShares", DC.format(report.publicShares()),
                "loansTotal", report.loansTotal().toString(),
                "treasuryStock", DC.format(report.treasuryStock()),
                "othersRRsStockRows", otherRRsStakes.toString());
    }

    /**
     * Returns the values for the broker screen template.
     *
     * @return template values by token name
     */
    public Map<String, String> getTemplateValues() {
        return templateValues;
    }
}
