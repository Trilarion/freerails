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

package freerails.model.terrain;

import freerails.util.collections.CollectionUtils;
import freerails.model.cargo.CargoConsumption;
import freerails.model.cargo.CargoConversion;
import freerails.model.cargo.CargoProduction;
import freerails.model.economy.Money;
import freerails.util.Identifiable;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.io.Serial;
import java.util.List;
import java.util.Random;

/**
 * Describes a terrain type, including its category, construction costs, and
 * cargo production, conversion, and consumption behavior.
 */
public final class Terrain extends Identifiable {

    @Serial
    private static final long serialVersionUID = 1L;

    private final String name;
    private final TerrainCategory category;
    private final Money trackConstructionCostPerMile;
    private final Money industryBuildCost;
    private final List<CargoProduction> productions;
    private final List<CargoConversion> conversions;
    private final List<CargoConsumption> consumptions;
    /** The number of variants; 0 if a scenario file does not state it, which means 1. */
    private final int variants;

    /**
     * Creates a terrain definition with the supplied cargo rules that has a single variant.
     *
     * @param id stable terrain identifier
     * @param name display name
     * @param category category used by map and city logic
     * @param trackConstructionCostPerMile cost of constructing track across this terrain per mile
     * @param industryBuildCost optional cost of constructing an industry on this terrain
     * @param productions cargo production rules
     * @param conversions cargo conversion rules
     * @param consumptions cargo consumption rules
     */
    public Terrain(int id, String name, TerrainCategory category, Money trackConstructionCostPerMile, @Nullable Money industryBuildCost, List<CargoProduction> productions, List<CargoConversion> conversions, List<CargoConsumption> consumptions) {
        this(id, name, category, trackConstructionCostPerMile, industryBuildCost, productions, conversions, consumptions, 1);
    }

    /**
     * Creates a terrain definition with the supplied cargo rules and number of variants.
     *
     * @param id stable terrain identifier
     * @param name display name
     * @param category category used by map and city logic
     * @param trackConstructionCostPerMile cost of constructing track across this terrain per mile
     * @param industryBuildCost optional cost of constructing an industry on this terrain
     * @param productions cargo production rules
     * @param conversions cargo conversion rules
     * @param consumptions cargo consumption rules
     * @param variants the number of variants, at least 1, see {@link #getVariants()}
     * @throws IllegalArgumentException if there is no variant
     */
    public Terrain(int id, String name, TerrainCategory category, Money trackConstructionCostPerMile,
                   @Nullable Money industryBuildCost, List<CargoProduction> productions,
                   List<CargoConversion> conversions, List<CargoConsumption> consumptions, int variants) {
        super(id);
        if (variants < 1) {
            throw new IllegalArgumentException("A terrain type needs at least one variant: " + variants);
        }
        this.name = Objects.requireNonNull(name);
        this.category = Objects.requireNonNull(category);
        this.trackConstructionCostPerMile = Objects.requireNonNull(trackConstructionCostPerMile);
        this.industryBuildCost = industryBuildCost;
        this.productions = CollectionUtils.verifyUnmodifiable(productions);
        this.conversions = CollectionUtils.verifyUnmodifiable(conversions);
        this.consumptions = CollectionUtils.verifyUnmodifiable(consumptions);
        this.variants = variants;
    }

    /** Returns the display name of this terrain type. */
    public String getName() {
        return name;
    }

    /** Returns the category that classifies this terrain type. */
    public TerrainCategory getCategory() {
        return category;
    }

    /** Returns the cost of constructing track across this terrain per mile. */
    public Money getTrackConstructionCostPerMile() {
        return trackConstructionCostPerMile;
    }

    /**
     * Returns the cost of constructing an industry on this terrain, or
     * {@code null} if industries cannot be built here.
     */
    public Money getIndustryBuildCost() {
        return industryBuildCost;
    }

    /** Returns the immutable cargo production rules for this terrain. */
    public List<CargoProduction> getProductions() {
        return productions;
    }

    /** Returns the immutable cargo conversion rules for this terrain. */
    public List<CargoConversion> getConversions() {
        return conversions;
    }

    /** Returns the immutable cargo consumption rules for this terrain. */
    public List<CargoConsumption> getConsumptions() {
        return consumptions;
    }

    /**
     * Returns the number of variants of this terrain type, at least 1. Variants only look
     * different; each tile states its own, counted from 0.
     */
    public int getVariants() {
        return Math.max(1, variants);
    }

    /**
     * Chooses a variant for a tile of this terrain type, each with the same probability.
     *
     * @param random the source of the random choice
     * @return the variant, counted from 0
     */
    public int chooseVariant(Random random) {
        return random.nextInt(getVariants());
    }
}
