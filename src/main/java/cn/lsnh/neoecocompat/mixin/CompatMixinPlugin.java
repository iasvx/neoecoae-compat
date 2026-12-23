package cn.lsnh.neoecocompat.mixin;

import net.neoforged.fml.loading.LoadingModList;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

/**
 * Only applies JEI chemical slot mixins when JEI, Mekanism, and Applied Mekanistics are all present.
 */
public final class CompatMixinPlugin implements IMixinConfigPlugin {
    private boolean enableJeiChemicalMixins;
    private boolean enableMekanismChemicalMixins;

    @Override
    public void onLoad(String mixinPackage) {
        LoadingModList mods = LoadingModList.get();
        this.enableMekanismChemicalMixins = mods != null
            && mods.getModFileById("mekanism") != null
            && mods.getModFileById("appmek") != null;
        this.enableJeiChemicalMixins = this.enableMekanismChemicalMixins
            && mods.getModFileById("jei") != null;
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (mixinClassName.endsWith("LargeWorkingStationCategoryMixin")
            || mixinClassName.endsWith("LargeWorkstationRecipeDisplayMixin")) {
            return enableJeiChemicalMixins;
        }
        if (mixinClassName.endsWith("LargeWorkstationRecipeSourcesMixin")) {
            return enableMekanismChemicalMixins;
        }
        if (mixinClassName.endsWith("ECOExternalProviderBlockingMixin")) {
            return CompatMixinPlugin.class.getClassLoader()
                .getResource("cn/dancingsnow/neoecoae/integration/ae2/ECOExternalProviderBlocking.class") != null;
        }
        if (mixinClassName.endsWith("MultiBlockPreviewInfoMixin")) {
            return CompatMixinPlugin.class.getClassLoader()
                .getResource("cn/dancingsnow/neoecoae/integration/common/xei/multiblock/MultiBlockPreviewInfo.class") != null;
        }
        if (mixinClassName.endsWith("MultiBlockInfoWrapperMixin")) {
            return CompatMixinPlugin.class.getClassLoader()
                .getResource("cn/dancingsnow/neoecoae/integration/common/xei/multiblock/MultiBlockInfoWrapper.class") != null;
        }
        return true;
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
