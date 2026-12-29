package cn.lsnh.neoecocompat.mixin;

import net.neoforged.fml.loading.LoadingModList;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.service.MixinService;

import java.util.List;
import java.util.Set;

/**
 * Safely gates optional mod mixins using LoadingModList + MixinService bytecode lookup
 * (matching NeoECOAE's ECOMixinLoadConfig so ModLauncher module isolation never silently drops mixins).
 */
public final class CompatMixinPlugin implements IMixinConfigPlugin {
    private boolean enableJeiChemicalMixins;
    private boolean enableMekanismMixins;
    private boolean enableMekanismChemicalMixins;
    private boolean enableAe2tsMixins;
    private boolean enableThunderboltMixins;

    @Override
    public void onLoad(String mixinPackage) {
        LoadingModList mods = LoadingModList.get();
        this.enableMekanismMixins = mods != null
            && mods.getModFileById("mekanism") != null;
        this.enableMekanismChemicalMixins = this.enableMekanismMixins
            && mods.getModFileById("appmek") != null;
        this.enableJeiChemicalMixins = this.enableMekanismChemicalMixins
            && mods.getModFileById("jei") != null;
        this.enableAe2tsMixins = mods != null
            && mods.getModFileById("ae2ts") != null;
        this.enableThunderboltMixins = mods != null
            && mods.getModFileById("thunderbolt") != null;
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (mixinClassName.endsWith("LargeWorkingStationCategoryMixin")) {
            return enableJeiChemicalMixins;
        }
        if (mixinClassName.endsWith("LargeWorkstationRecipeDisplayMixin")) {
            return classExists("cn.dancingsnow.neoecoae.integration.common.xei.recipe.LargeWorkstationRecipeDisplay");
        }
        if (mixinClassName.endsWith("WorkstationItemStackRendererMixin")) {
            return classExists("cn.dancingsnow.neoecoae.integration.jei.WorkstationItemStackRenderer")
                && classExists("cn.dancingsnow.neoecoae.grid.crafting.display.format.BigNumberFormatter");
        }
        if (mixinClassName.endsWith("LargeWorkstationRecipeSourcesMixin")
            || mixinClassName.endsWith("ECOWorkstationModulesMixin")) {
            return enableMekanismMixins;
        }
        if (mixinClassName.endsWith("CrystalScienceWorkstationRecipesMixin")) {
            return enableMekanismChemicalMixins
                && classExists("cn.dancingsnow.neoecoae.recipe.CrystalScienceWorkstationRecipes");
        }
        if (mixinClassName.endsWith("ECOExternalProviderBlockingMixin")) {
            return classExists("cn.dancingsnow.neoecoae.integration.ae2.ECOExternalProviderBlocking");
        }
        if (mixinClassName.endsWith("MultiBlockPreviewInfoMixin")) {
            return classExists("cn.dancingsnow.neoecoae.integration.common.xei.multiblock.MultiBlockPreviewInfo");
        }
        if (mixinClassName.endsWith("MultiBlockInfoWrapperMixin")) {
            return classExists("cn.dancingsnow.neoecoae.integration.common.xei.multiblock.MultiBlockInfoWrapper");
        }
        if (mixinClassName.endsWith("TieredWorkstationAe2tsReceiverMixin")) {
            return enableAe2tsMixins
                && classExists("org.ae2ts.ae2ts.crafting.EulerBatchDispatch$Receiver");
        }
        if (mixinClassName.endsWith("TimeWorkstationCardMixin")) {
            return enableAe2tsMixins
                && classExists("org.ae2ts.ae2ts.compat.TimeWorkstationCard");
        }
        if (mixinClassName.endsWith("TieredWorkstationThunderboltBatchMixin")) {
            return enableThunderboltMixins
                && classExists("com.moakiee.thunderbolt.api.crafting.batch.IBatchCraftingProvider")
                && classExists("com.moakiee.thunderbolt.api.crafting.batch.BatchJobView");
        }
        return true;
    }

    private static boolean classExists(String binaryName) {
        try {
            if (MixinService.getService().getBytecodeProvider().getClassNode(binaryName, false) != null) {
                return true;
            }
        } catch (Throwable ignored) {
            // Fall through to classloader resource probe
        }
        String resource = binaryName.replace('.', '/') + ".class";
        ClassLoader cl = CompatMixinPlugin.class.getClassLoader();
        return cl != null && cl.getResource(resource) != null;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
}
