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
import org.spongepowered.asm.mixin.Unique;
import yesman.epicfight.api.animation.AnimationManager;
import yesman.epicfight.api.animation.AnimationPlayer;
import yesman.epicfight.api.animation.LivingMotion;
import yesman.epicfight.api.animation.LivingMotions;
import yesman.epicfight.api.animation.types.DynamicAnimation;
import yesman.epicfight.api.animation.types.LayerOffAnimation;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.api.asset.AssetAccessor;
import yesman.epicfight.api.client.animation.ClientAnimator;
import yesman.epicfight.config.ClientConfig;
import yesman.epicfight.model.armature.types.ToolHolderArmature;
import yesman.epicfight.skill.SkillContainer;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

import javax.annotation.Nullable;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

public class EFNCompat {

    @Unique
    private static final String EF_UCHI$YAMATO_ANIM_FOLDER = "biped/yamato/";
    @Unique
    private static final String EF_UCHI$DODGE_ANIM_FOLDER = "biped/dodge/";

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

    /**
     * Finds the animation that is actually posing Tool_L right now (top-most visible layer whose
     * joint mask includes it, else the base layer), and flips unless it is a Yamato animation.
     */
    @Unique
    public static boolean efUchi$shouldFlipToolL(LivingEntityPatch<?> patch) {
        if (patch == null || !patch.isLogicalClient()) return false;
        if (!(patch.getArmature() instanceof ToolHolderArmature tools)) return false;
        ClientAnimator animator = patch.getClientAnimator();
        if (animator == null) return false;

        String toolL = tools.leftToolJoint().getName();
        AssetAccessor<?>[] source = new AssetAccessor<?>[1];

        animator.iterVisibleLayersUntilFalse(layer -> {
            AssetAccessor<? extends DynamicAnimation> playing = layer.animationPlayer.getAnimation();
            if (playing == null || playing.get() == null || playing.get() instanceof LayerOffAnimation) {
                return true;   // empty or fading out: look at the layer below
            }
            DynamicAnimation anim = playing.get();
            boolean drivesToolL = anim.getJointMaskEntry(patch, true)
                    .map(mask -> !mask.isMasked(layer.getLivingMotion(patch, true), toolL))
                    .orElse(true);
            if (drivesToolL) {
                source[0] = anim.getRealAnimation();
                return false;
            }
            return true;
        });

        if (source[0] == null) {
            AnimationPlayer base = animator.getPlayerFor(null);
            if (base == null || base.getAnimation() == null || base.getAnimation().get() == null) return false;
            source[0] = base.getAnimation().get().getRealAnimation();
        }
        return !efUchi$isYamatoAnimation(source[0]);
    }

    @Unique
    public static boolean efUchi$isYamatoAnimation(AssetAccessor<?> animation) {
        if (animation == null) return false;
        ResourceLocation id = animation.registryName();
        if (id == null) return false;
        boolean ourNamespace = "efn".equals(id.getNamespace())
                || EpicFightUchigatanaAdjustments.MODID.equals(id.getNamespace());   // includes YAMATO_SHEATH
        return ourNamespace && (id.getPath().startsWith(EF_UCHI$YAMATO_ANIM_FOLDER) || id.getPath().startsWith(EF_UCHI$DODGE_ANIM_FOLDER));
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
