package net.kenji.ef_uchigatana_adjustments.compat;

import com.asanginxst.epicfightx.gameassets.animations.AnimationsX;
import com.electronwill.nightconfig.core.file.CommentedFileConfig;
import com.hm.efn.skill.weapon_passive.HfBladePassive;
import net.kenji.ef_uchigatana_adjustments.ConfigCommon;
import net.kenji.ef_uchigatana_adjustments.EpicFightUchigatanaAdjustments;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.event.AddPackFindersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;
import yesman.epicfight.api.animation.AnimationManager;
import yesman.epicfight.api.animation.LivingMotion;
import yesman.epicfight.api.animation.LivingMotions;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.config.ClientConfig;
import yesman.epicfight.skill.SkillContainer;

import javax.annotation.Nullable;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

public class EFNCompat {

    public static AnimationManager.AnimationAccessor<? extends StaticAnimation> getHFBladeSwapAnimation(LivingMotion livingMotion, AnimationManager.AnimationAccessor<? extends StaticAnimation> original){
        if(EpicFightUchigatanaAdjustments.EFX_LOADED){
            if(ConfigCommon.SWAP_HF_BLADE_LIVING_ANIMATIONS.get()){
                if (livingMotion.equals(LivingMotions.RUN)) {
                    return AnimationsX.BIPED_RUN_UCHIGATANA_SHEATHING;
                } else if (livingMotion.equals(LivingMotions.JUMP)) {
                    return AnimationsX.BIPED_JUMP;
                } else if (livingMotion.equals(LivingMotions.FALL)) {
                    return AnimationsX.BIPED_FALL;
                }
            }
        }
        return original;
    }
    public static boolean tryUnsheath(SkillContainer container) {
        if (container.getSkill() instanceof HfBladePassive passive) {
            passive.murasamaSwordOut(container);
            return true;
        }
        return false;
    }

    @Mod.EventBusSubscriber(modid = EpicFightUchigatanaAdjustments.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static class EFNEvents {

        @SubscribeEvent
        public static void addPacks(AddPackFindersEvent e) {
            if (e.getPackType() != PackType.CLIENT_RESOURCES) return;

            // Pack ROOT folder, not the json
            Path root = ModList.get().getModFileById(EpicFightUchigatanaAdjustments.MODID)
                    .getFile().findResource("resourcepacks/hf_blade_yamato");

            Pack pack = Pack.readMetaAndCreate(
                    EpicFightUchigatanaAdjustments.MODID + "_hf_blade_yamato",
                    Component.literal("Uchigatana Adjustments: HF-Blade Yamato"),
                    true,
                    name -> new GatedPackResources(name, root),
                    PackType.CLIENT_RESOURCES, Pack.Position.TOP, PackSource.BUILT_IN);
            if (pack != null) e.addRepositorySource(consumer -> consumer.accept(pack));
        }

        public static boolean enabled() {
            if (ConfigCommon.SPEC.isLoaded()) {
                return ConfigCommon.EFN_YAMATO_HF_BLADE.get();
            }
            return readEarly();
        }

        private static Boolean efUchi$earlyValue;

        private static synchronized boolean readEarly() {
            if (efUchi$earlyValue != null) return efUchi$earlyValue;

            ForgeConfigSpec.ConfigValue<Boolean> value = ConfigCommon.EFN_YAMATO_HF_BLADE;
            boolean result = value.getDefault();

            Path file = FMLPaths.CONFIGDIR.get().resolve(EpicFightUchigatanaAdjustments.MODID + "-common.toml");
            if (Files.exists(file)) {
                try (CommentedFileConfig cfg = CommentedFileConfig.builder(file).sync().build()) {
                    cfg.load();
                    result = cfg.getOrElse(value.getPath(), result);
                } catch (Exception e) {
                    // unreadable file: fall back to the default
                }
            }

            efUchi$earlyValue = result;
            return result;
        }

        static final class GatedPackResources extends PathPackResources {
            GatedPackResources(String name, Path root) { super(name, root, true); }

            @Override
            public @Nullable IoSupplier<InputStream> getResource(PackType type, ResourceLocation loc) {
                return enabled() ? super.getResource(type, loc) : null;
            }

            @Override
            public void listResources(PackType type, String ns, String path, ResourceOutput out) {
                if (enabled()) super.listResources(type, ns, path, out);
            }
        }
    }
}
