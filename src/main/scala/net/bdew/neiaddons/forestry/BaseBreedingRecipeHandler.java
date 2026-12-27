/*
 * Copyright (c) bdew, 2013 - 2015 https://github.com/bdew/neiaddons This mod is distributed under the terms of the
 * Minecraft Mod Public License 1.0, or MMPL. Please check the contents of the license located in
 * http://bdew.net/minecraft-mod-public-license/
 */

package net.bdew.neiaddons.forestry;

import static com.gtnewhorizon.gtnhlib.util.numberformatting.NumberFormatUtil.formatNumber;

import java.awt.Point;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

import net.bdew.neiaddons.Utils;
import net.bdew.neiaddons.forestry.requirements.RequirementKind;
import net.bdew.neiaddons.forestry.requirements.RequirementRenderer;
import net.bdew.neiaddons.forestry.requirements.RequirementResolvers;
import net.bdew.neiaddons.utils.ColorUtils;
import net.bdew.neiaddons.utils.LabeledPositionedStack;
import net.minecraft.client.resources.I18n;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumChatFormatting;

import com.gtnewhorizon.gtnhlib.util.numberformatting.options.FormatOptions;

import codechicken.lib.gui.GuiDraw;
import codechicken.nei.PositionedStack;
import codechicken.nei.guihook.GuiContainerManager;
import codechicken.nei.recipe.GuiRecipe;
import codechicken.nei.recipe.HandlerInfo;
import codechicken.nei.recipe.TemplateRecipeHandler;
import forestry.api.genetics.IAlleleSpecies;
import forestry.api.genetics.IIndividual;
import forestry.api.genetics.IMutation;
import forestry.api.genetics.ISpeciesRoot;

public abstract class BaseBreedingRecipeHandler extends TemplateRecipeHandler {

    public static final int REQUIREMENT_ROW_OFFSET = 20;
    private static final FormatOptions MUTATION_CHANCE_FORMAT = new FormatOptions().setDecimalPlaces(6);

    private final ISpeciesRoot speciesRoot;

    public BaseBreedingRecipeHandler(ISpeciesRoot root) {
        this.speciesRoot = root;
    }

    public class CachedBreedingRecipe extends CachedRecipe {

        LabeledPositionedStack parrent1, parrent2, result;
        public float chance;
        public Collection<String> requirements;
        public Boolean derp = false;
        private final RequirementRenderer requirementRenderer;

        public CachedBreedingRecipe(IMutation mutation) {
            ItemStack stackParent1 = GeneticsUtils
                    .stackFromSpecies(mutation.getAllele0(), GeneticsUtils.RecipePosition.Parent1);
            ItemStack stackParent2 = GeneticsUtils
                    .stackFromSpecies(mutation.getAllele1(), GeneticsUtils.RecipePosition.Parent2);
            ItemStack stackResult = GeneticsUtils.stackFromSpecies(
                    (IAlleleSpecies) mutation.getTemplate()[0],
                    GeneticsUtils.RecipePosition.Offspring);

            parrent1 = new LabeledPositionedStack(stackParent1, 22, 19, mutation.getAllele0().getName(), 13);
            parrent2 = new LabeledPositionedStack(stackParent2, 75, 19, mutation.getAllele1().getName(), 13);
            result = new LabeledPositionedStack(stackResult, 129, 19, mutation.getTemplate()[0].getName(), 13);
            chance = mutation.getBaseChance();

            requirementRenderer = new RequirementRenderer(
                    RequirementResolvers.resolve(mutation, mutation.getAllele0(), RequirementKind.MUTATION_RESOURCE),
                    22 + 78 + 1,
                    19);

            try {
                requirements = mutation.getSpecialConditions();
            } catch (Throwable t) {
                AddonForestry.instance.logSevereExc(
                        t,
                        "Error in mutation.getSpecialConditions for mutation %s + %s -> %s",
                        mutation.getAllele0().getUID(),
                        mutation.getAllele1().getUID(),
                        mutation.getTemplate()[0].getUID());
                requirements = Collections.singletonList(EnumChatFormatting.RED + "Error! See log for details");
                derp = true;
            }

            if (requirements == null) {
                AddonForestry.instance.logWarning(
                        "Mutation %s + %s -> %s is returning null from getSpecialConditions",
                        mutation.getAllele0().getUID(),
                        mutation.getAllele1().getUID(),
                        mutation.getTemplate()[0].getUID());
                requirements = new ArrayList<String>();
            }
        }

        @Override
        public PositionedStack getResult() {
            return result;
        }

        @Override
        public ArrayList<PositionedStack> getIngredients() {
            ArrayList<PositionedStack> list = new ArrayList<PositionedStack>();
            list.add(parrent1);
            list.add(parrent2);
            list.addAll(requirementRenderer.asStacks());
            return list;
        }
    }

    @Override
    public void loadCraftingRecipes(String outputId, Object... results) {
        if (outputId.equals("item")) {
            loadCraftingRecipes((ItemStack) results[0]);
            return;
        }

        if (!outputId.equals(getRecipeIdent())) {
            return;
        }

        for (IMutation mutation : speciesRoot.getMutations(false)) {
            if (!mutation.isSecret() || AddonForestry.showSecret) {
                arecipes.add(new CachedBreedingRecipe(mutation));
            }
        }
    }

    @Override
    public void loadCraftingRecipes(ItemStack result) {
        if (!speciesRoot.isMember(result)) {
            return;
        }
        IIndividual resultIndividual = speciesRoot.getMember(result);
        if (resultIndividual == null) {
            AddonForestry.instance.logWarning("IIndividual is null searching recipe for %s", result.toString());
            return;
        }
        if (resultIndividual.getGenome() == null) {
            AddonForestry.instance.logWarning("Genome is null when searching recipe for %s", result.toString());
            return;
        }
        if (resultIndividual.getGenome().getPrimary() == null) {
            AddonForestry.instance.logWarning("Species is null when searching recipe for %s", result.toString());
            return;
        }
        IAlleleSpecies species = resultIndividual.getGenome().getPrimary();

        for (IMutation mutation : speciesRoot.getMutations(false)) {
            if (mutation.getTemplate()[0].equals(species)) {
                if (!mutation.isSecret() || AddonForestry.showSecret) {
                    arecipes.add(new CachedBreedingRecipe(mutation));
                }
            }
        }
    }

    @Override
    public void loadUsageRecipes(ItemStack ingredient) {
        if (speciesRoot.isMember(ingredient)) {
            IIndividual individual = speciesRoot.getMember(ingredient);
            if (individual != null && individual.getGenome() != null && individual.getGenome().getPrimary() != null) {
                IAlleleSpecies species = individual.getGenome().getPrimary();
                for (IMutation mutation : speciesRoot.getMutations(false)) {
                    if ((mutation.getAllele0().equals(species) || mutation.getAllele1().equals(species))
                            && (!mutation.isSecret() || AddonForestry.showSecret)) {
                        arecipes.add(new CachedBreedingRecipe(mutation));
                    }
                }
            }
        }

        for (IMutation mutation : speciesRoot.getMutations(false)) {
            if (!mutation.isSecret() || AddonForestry.showSecret) {
                CachedBreedingRecipe recipe = new CachedBreedingRecipe(mutation);
                if (recipe.requirementRenderer.contains(ingredient) && !arecipes.contains(recipe)) {
                    arecipes.add(recipe);
                }
            }
        }
    }

    @Override
    public void loadTransferRects() {
        transferRects.add(new RecipeTransferRect(new Rectangle(49, 19, 15, 15), getRecipeIdent()));
        transferRects.add(new RecipeTransferRect(new Rectangle(98, 19, 21, 18), getRecipeIdent()));
    }

    @Override
    public void drawExtras(int recipe) {
        CachedBreedingRecipe rec = (CachedBreedingRecipe) arecipes.get(recipe);
        rec.result.drawLabel();
        rec.parrent1.drawLabel();
        rec.parrent2.drawLabel();

        String chanceText = getChanceText(rec);

        if (rec.derp) {
            Utils.drawCenteredString(
                    EnumChatFormatting.OBFUSCATED + "DERP",
                    108,
                    8,
                    ColorUtils.neiChanceTextRed.getColor());
        } else if (!rec.requirements.isEmpty() && AddonForestry.showReqs) {
            Utils.drawCenteredString("[" + chanceText + "]", 108, 8, ColorUtils.neiChanceTextRed.getColor());
        } else {
            Utils.drawCenteredString(chanceText, 108, 8, ColorUtils.neiChanceTextNormal.getColor());
        }
    }

    @Override
    public int getRecipeHeight(int recipe) {
        return HandlerInfo.DEFAULT_HEIGHT + REQUIREMENT_ROW_OFFSET;
    }

    public abstract String getRecipeIdent();

    protected float getDisplayedChance(float baseChance) {
        return baseChance;
    }

    private String getChanceText(CachedBreedingRecipe recipe) {
        return formatNumber(getDisplayedChance(recipe.chance), MUTATION_CHANCE_FORMAT) + "%";
    }

    @Override
    public String getGuiTexture() {
        return "neiaddons:textures/gui/breeding.png";
    }

    @Override
    public List<String> handleItemTooltip(GuiRecipe<?> gui, ItemStack stack, List<String> currenttip, int recipe) {
        return currenttip;
    }

    @Override
    public List<String> handleTooltip(GuiRecipe<?> gui, List<String> currenttip, int recipe) {
        CachedBreedingRecipe rec = (CachedBreedingRecipe) arecipes.get(recipe);
        if (GuiContainerManager.shouldShowTooltip(gui) && currenttip.isEmpty()) {
            Point offset = gui.getRecipePosition(recipe);
            Point pos = GuiDraw.getMousePosition();
            Point relMouse = new Point(pos.x - gui.guiLeft - offset.x, pos.y - gui.guiTop - offset.y);
            if (AddonForestry.showReqs && !rec.requirements.isEmpty()) {
                if (new Rectangle(108 - 24, 8 - 2, 48, 12).contains(relMouse)) {
                    currenttip.addAll(rec.requirements);
                    currenttip.add(I18n.format("bdew.neiaddons.breeding.mutationchance") + ": " + getChanceText(rec));
                    return currenttip;
                }
            }
        }
        return super.handleTooltip(gui, currenttip, recipe);
    }

    @Override
    public final String getRecipeName() {
        return I18n.format("bdew.neiaddons.breeding." + getRecipeIdent());
    }
}
