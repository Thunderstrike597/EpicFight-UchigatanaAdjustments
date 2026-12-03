package net.kenji.ef_uchigatana_adjustments.mixins.compat.efn;

import com.hm.efn.animations.types.dodge.EFNDodgeAnimation_YAMATO;
import com.hm.efn.client.renderer.RenderMurasama;
import com.hm.efn.gameasset.animations.EFNHfBladeAnimations;
import com.mojang.blaze3d.vertex.PoseStack;
import net.kenji.ef_uchigatana_adjustments.compat.EFNCompat;
import net.kenji.ef_uchigatana_adjustments.compat.SwordSoaringCompat;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import org.jline.utils.Log;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import yesman.epicfight.api.animation.AnimationPlayer;
import yesman.epicfight.api.animation.Joint;
import yesman.epicfight.api.animation.types.DynamicAnimation;
import yesman.epicfight.api.animation.types.LayerOffAnimation;
import yesman.epicfight.api.animation.types.LinkAnimation;
import yesman.epicfight.api.asset.AssetAccessor;
import yesman.epicfight.api.client.animation.ClientAnimator;
import yesman.epicfight.api.model.Armature;
import yesman.epicfight.api.utils.math.OpenMatrix4f;
import yesman.epicfight.api.utils.math.Vec3f;
import yesman.epicfight.api.utils.math.Vec4f;
import yesman.epicfight.model.armature.types.ToolHolderArmature;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;

import java.util.Arrays;

@Mixin(value = RenderMurasama.class, remap = false)
public abstract class MixinRenderMurasama {

    // Sheath centre in MESH space (same coordinates as the vertex positions in yamato_dmc4.json)
    @Unique private static final float EFUCHI$PX = 0.0F, EFUCHI$PY = 0.0F, EFUCHI$PZ = 0.0F; // fill in

    @Unique private static final ResourceLocation EFUCHI$HF_BLADE = ResourceLocation.fromNamespaceAndPath("efn", "hf_blade");
    // 180° roll around the joint's forward axis. Try X/Y/Z if Z isn't the forward axis on this rig.
    @Unique private static final OpenMatrix4f EFUCHI$FLIP = OpenMatrix4f.createRotatorDeg(180.0F, Vec3f.Y_AXIS);

    @Unique private boolean efUchi$soaring;
    @Unique private boolean efUchi$flipThisDraw;

    @Unique private boolean efUchi$forceSheath;

    // Blade nudge in Tool_R local space (+Z = back toward the hand / pommel)
    @Unique private static final float EFUCHI$BLADE_OFFSET_Z = 0.12F; // tune in small steps

    @Unique private float efUchi$hfWeight; // 0 = Yamato-posed, 1 = HF-posed (needs flip/nudge)

    @Inject(method = "renderItemInHand", at = @At("HEAD"))
    private void efUchi$captureState(ItemStack stack, LivingEntityPatch<?> entitypatch, InteractionHand hand,
                                     OpenMatrix4f[] poses, MultiBufferSource buffer, PoseStack poseStack,
                                     int packedLight, float partialTicks, CallbackInfo ci) {
        this.efUchi$soaring = entitypatch instanceof PlayerPatch<?> p && SwordSoaringCompat.isFlying(p);

        boolean yamatoHf = EFUCHI$HF_BLADE.equals(ForgeRegistries.ITEMS.getKey(stack.getItem()))
                && EFNCompat.EFNEvents.enabled();

        this.efUchi$hfWeight = (hand == InteractionHand.MAIN_HAND && yamatoHf && entitypatch != null)
                ? efUchi$toolLHfWeight(entitypatch, partialTicks)
                : 0.0F;

        this.efUchi$forceSheath = yamatoHf && !this.efUchi$soaring
                && entitypatch != null && efUchi$inSheathedWindow(entitypatch);
    }

    /** How much of Tool_L's current pose comes from an HF (non-Yamato) animation, blended across transitions. */
    @Unique
    private static float efUchi$toolLHfWeight(LivingEntityPatch<?> patch, float partialTicks) {
        if (!patch.isLogicalClient() || !(patch.getArmature() instanceof ToolHolderArmature tools)) return 1.0F;
        ClientAnimator animator = patch.getClientAnimator();
        if (animator == null) return 1.0F;

        String toolL = tools.leftToolJoint().getName();
        AnimationPlayer[] driving = new AnimationPlayer[1];

        // Same layer walk as efUchi$shouldFlipToolL, but keep the PLAYER (we need its elapsed time)
        animator.iterVisibleLayersUntilFalse(layer -> {
            AssetAccessor<? extends DynamicAnimation> playing = layer.animationPlayer.getAnimation();
            if (playing == null || playing.get() == null || playing.get() instanceof LayerOffAnimation) return true;
            boolean drivesToolL = playing.get().getJointMaskEntry(patch, true)
                    .map(mask -> !mask.isMasked(layer.getLivingMotion(patch, true), toolL))
                    .orElse(true);
            if (drivesToolL) { driving[0] = layer.animationPlayer; return false; }
            return true;
        });
        if (driving[0] == null) driving[0] = animator.getPlayerFor(null);

        AnimationPlayer player = driving[0];
        if (player == null || player.getAnimation() == null || player.getAnimation().get() == null) return 1.0F;
        DynamicAnimation anim = player.getAnimation().get();

        if (anim instanceof LinkAnimation link) {
            float total = link.getTotalTime();
            float time = Mth.lerp(partialTicks, player.getPrevElapsedTime(), player.getElapsedTime());
            float progress = total <= 0.0F ? 1.0F : Mth.clamp(time / total, 0.0F, 1.0F);

            float from = efUchi$needsFlip(link.getFromAnimation()) ? 1.0F : 0.0F;
            float to   = efUchi$needsFlip(link.getNextAnimation()) ? 1.0F : 0.0F;
            return Mth.lerp(progress, from, to);
        }
        return efUchi$needsFlip(anim.getRealAnimation()) ? 1.0F : 0.0F;
    }

    /** The Yamato steps are authored for the unflipped Yamato mesh; everything else (HF anims) needs the correction. */
    @Unique
    private static boolean efUchi$needsFlip(AssetAccessor<? extends DynamicAnimation> animation) {
        if (animation == null || animation.get() == null) return true;
        return !(animation.get().getRealAnimation().get() instanceof EFNDodgeAnimation_YAMATO);
    }

    @Redirect(method = "renderItemInHand",
            at = @At(value = "INVOKE",
                    target = "Lyesman/epicfight/api/model/Armature;getPoseMatrices()[Lyesman/epicfight/api/utils/math/OpenMatrix4f;"))
    private OpenMatrix4f[] efUchi$adjustYamatoJoints(Armature armature) {
        OpenMatrix4f[] poses = armature.getPoseMatrices();
        float w = this.efUchi$hfWeight;
        if (w <= 0.0F) return poses;

        OpenMatrix4f[] copy = Arrays.copyOf(poses, poses.length);

        // --- Tool_L: flip the sheath around its centre, scaled by the blend weight ---
        Joint toolL = armature.searchJointByName("Tool_L");
        if (toolL != null) {
            OpenMatrix4f toOrigin = toolL.getToOrigin();
            OpenMatrix4f bind = OpenMatrix4f.invert(toOrigin, null);

            Vec4f p = OpenMatrix4f.transform(toOrigin, new Vec4f(EFUCHI$PX, EFUCHI$PY, EFUCHI$PZ, 1.0F), null);
            OpenMatrix4f pivoted = OpenMatrix4f.createTranslation(p.x, p.y, p.z);
            pivoted = OpenMatrix4f.mul(pivoted, OpenMatrix4f.createRotatorDeg(180.0F * w, Vec3f.Y_AXIS), null);
            pivoted = OpenMatrix4f.mul(pivoted, OpenMatrix4f.createTranslation(-p.x, -p.y, -p.z), null);

            OpenMatrix4f localFlip = OpenMatrix4f.mul(bind, OpenMatrix4f.mul(pivoted, toOrigin, null), null);
            copy[toolL.getId()] = OpenMatrix4f.mul(poses[toolL.getId()], localFlip, null);
        }

        // --- Tool_R: blade nudge, scaled by the same weight ---
        Joint toolR = armature.searchJointByName("Tool_R");
        if (toolR != null) {
            OpenMatrix4f toOrigin = toolR.getToOrigin();
            OpenMatrix4f bind = OpenMatrix4f.invert(toOrigin, null);

            OpenMatrix4f shift = OpenMatrix4f.createTranslation(0.0F, 0.0F, EFUCHI$BLADE_OFFSET_Z * w);
            OpenMatrix4f localShift = OpenMatrix4f.mul(bind, OpenMatrix4f.mul(shift, toOrigin, null), null);
            copy[toolR.getId()] = OpenMatrix4f.mul(poses[toolR.getId()], localShift, null);
        }

        return copy;
    }

    @Redirect(method = "renderItemInHand",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/nbt/CompoundTag;getInt(Ljava/lang/String;)I", remap = true))
    private int efUchi$overrideSheathTag(CompoundTag tag, String key) {
        if (this.efUchi$soaring) return 0;
        if (this.efUchi$forceSheath) return 1;
        return tag.getInt(key);
    }

    @Unique
    private static boolean efUchi$inSheathedWindow(LivingEntityPatch<?> patch) {
        AnimationPlayer player = patch.getAnimator().getPlayerFor(null);
        if (player == null || player.getAnimation() == null) return false;

        Object current = player.getAnimation().get();
        float t = player.getElapsedTime();

        // BLADE_IN -> BLADE_OUT
        return efUchi$window(current, EFNHfBladeAnimations.HF_BLADE_Y,    t, 0.26F, 0.553F)
                || efUchi$window(current, EFNHfBladeAnimations.HF_BLADE_XY,   t, 0.30F, 0.52F)
                || efUchi$window(current, EFNHfBladeAnimations.HF_BLADE_XXY,  t, 0.13F, 0.30F)
                || efUchi$window(current, EFNHfBladeAnimations.HF_BLADE_XXXY, t, 0.31F, 0.65F)
                // start -> BLADE_OUT (no BLADE_IN; check these in game)
                || efUchi$window(current, EFNHfBladeAnimations.HF_BLADE_Y_CHARGE,         t, 0.0F, 1.08333F)
                || efUchi$window(current, EFNHfBladeAnimations.HF_BLADE_Y_CHARGE_THROUGH, t, 0.0F, 1.08333F)
                || efUchi$window(current, EFNHfBladeAnimations.HF_BLADE_XY_CHARGE,        t, 0.0F, 1.3333F)
                || efUchi$window(current, EFNHfBladeAnimations.HF_BLADE_XXY_CHARGE,       t, 0.0F, 1.06F)
                || efUchi$window(current, EFNHfBladeAnimations.HF_BLADE_XXXY_CHARGE,      t, 0.0F, 1.01F)
                || efUchi$window(current, EFNHfBladeAnimations.HF_BLADE_Y_CHARGE_AIR,     t, 0.0F, 1.01F)
                || efUchi$window(current, EFNHfBladeAnimations.HF_BLADE_Y_AIR,            t, 0.0F, 0.48333F)
                || efUchi$window(current, EFNHfBladeAnimations.HF_BLADE_DASH_Y,           t, 0.0F, 0.15F);
    }


    @Unique
    private static boolean efUchi$window(Object current, AssetAccessor<?> anim, float t, float start, float end) {
        return anim != null && current == anim.get() && t >= start && t < end;
    }


}