package dev.fweigel.happyghastutils.client.compat;

import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

/** Applies the Xaero mixins only when Xaero's World Map is installed. */
public final class XaeroMixinPlugin implements IMixinConfigPlugin {

    private static final boolean WORLD_MAP = FabricLoader.getInstance().isModLoaded("xaeroworldmap");

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        return WORLD_MAP;
    }

    @Override public void onLoad(String mixinPackage) {}
    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
    @Override public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
}
