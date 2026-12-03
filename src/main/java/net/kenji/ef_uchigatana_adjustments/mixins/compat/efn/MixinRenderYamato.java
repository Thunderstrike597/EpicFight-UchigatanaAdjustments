package net.kenji.ef_uchigatana_adjustments.mixins.compat.efn;

import com.hm.efn.client.renderer.RenderMurasama;
import com.hm.efn.client.renderer.RenderYamato_DMC;
import com.hm.efn.gameasset.EFNAnimations;
import com.hm.efn.gameasset.animations.EFNYamatoAnimations;
import com.mojang.blaze3d.vertex.PoseStack;
import net.kenji.ef_uchigatana_adjustments.compat.SwordSoaringCompat;
import net.kenji.ef_uchigatana_adjustments.EpicFightUchigatanaAdjustments;
import net.kenji.ef_uchigatana_adjustments.compat.efn.YamatoSheathManager;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import yesman.epicfight.api.animation.AnimationPlayer;
import yesman.epicfight.api.animation.types.DynamicAnimation;
import yesman.epicfight.api.animation.types.LayerOffAnimation;
import yesman.epicfight.api.client.animation.ClientAnimator;
import yesman.epicfight.api.utils.math.Vec3f;
import yesman.epicfight.api.asset.AssetAccessor;
import yesman.epicfight.api.client.model.SkinnedMesh;
import yesman.epicfight.api.model.Armature;
import yesman.epicfight.api.utils.math.OpenMatrix4f;
import yesman.epicfight.model.armature.types.ToolHolderArmature;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;

import java.util.Arrays;
import java.util.Objects;

@Mixin(value = RenderYamato_DMC.class, remap = false)
public abstract class MixinRenderYamato {


    @Shadow
    private static boolean isUseMesh2(DynamicAnimation animation) {
        return animation.getRealAnimation().equals(EFNYamatoAnimations.YAMATO_NORMAL_AUTO3) || animation.getRealAnimation().equals(EFNYamatoAnimations.YAMATO_EXTEND_AUTO3) || animation.getRealAnimation().equals(EFNYamatoAnimations.YAMATO_EXTEND_AUTO4) || animation.getRealAnimation().equals(EFNYamatoAnimations.YAMATO_EXTEND_AUTO5) || animation.getRealAnimation().equals(EFNYamatoAnimations.YAMATO_AERIALRAVE_AUTO1) || animation.getRealAnimation().equals(EFNYamatoAnimations.YAMATO_AERIALRAVE_AUTO2) || animation.getRealAnimation().equals(EFNYamatoAnimations.YAMATO_AERIALRAVE_AUTO3) || animation.getRealAnimation().equals(EFNYamatoAnimations.YAMATO_DIVORCE_AUTO1) || animation.getRealAnimation().equals(EFNYamatoAnimations.YAMATO_DIVORCE_AUTO2) || animation.getRealAnimation().equals(EFNYamatoAnimations.YAMATO_DIVORCE_AUTO3) || animation.getRealAnimation().equals(EFNYamatoAnimations.YAMATO_VOLCANOL_ALL) || animation.getRealAnimation().equals(EFNYamatoAnimations.YAMATO_VOLCANOL_CHARGE) || animation.getRealAnimation().equals(EFNYamatoAnimations.YAMATO_VOLCANOL) || animation.getRealAnimation().equals(EFNYamatoAnimations.YAMATO_JUDEMENCUT) || animation.getRealAnimation().equals(EFNYamatoAnimations.YAMATO_JUDEMENCUT_CHARGE) || animation.getRealAnimation().equals(EFNYamatoAnimations.YAMATO_JUDEMENCUT_JUST) || animation.getRealAnimation().equals(EFNYamatoAnimations.YAMATO_JUDEMENCUT_JUST_MOB) || animation.getRealAnimation().equals(EFNYamatoAnimations.YAMATO_JUDEMENCUT_ALL) || animation.getRealAnimation().equals(EFNYamatoAnimations.YAMATO_REPAIDSLASH) || animation.getRealAnimation().equals(EFNYamatoAnimations.YAMATO_REPAIDSLASH_MOB) || animation.getRealAnimation().equals(EFNYamatoAnimations.YAMATO_FLARECUT) || animation.getRealAnimation().equals(EFNYamatoAnimations.YAMATO_FLARECUT_REPAID) || animation.getRealAnimation().equals(EFNYamatoAnimations.YAMATO_FLARECUT_RISING) || animation.getRealAnimation().equals(EFNYamatoAnimations.YAMATO_UPPERSLASH) || animation.getRealAnimation().equals(EFNYamatoAnimations.YAMATO_UPPERSLASH_HOLD) || animation.getRealAnimation().equals(EFNYamatoAnimations.YAMATO_DRIVE) || animation.getRealAnimation().equals(EFNYamatoAnimations.YAMATO_DRIVE_MOB) || animation.getRealAnimation().equals(EFNYamatoAnimations.YAMATO_STOMP) || animation.getRealAnimation().equals(EFNYamatoAnimations.YAMATO_AIRFLUSH) || animation.getRealAnimation().equals(EFNYamatoAnimations.YAMATO_HELMBREAKER) || animation.getRealAnimation().equals(EFNYamatoAnimations.YAMATO_ORBIT_1) || animation.getRealAnimation().equals(EFNYamatoAnimations.YAMATO_ORBIT_2) || animation.getRealAnimation().equals(EFNAnimations.DMC5_V_JC);
    }

    @Shadow
    @Final
    private ResourceLocation mesh2Texture;

    @Shadow
    @Final
    private ResourceLocation mesh2TextureL;

    @Shadow
    @Final
    private ResourceLocation mesh1Texture;

    @Shadow
    @Final
    private ResourceLocation mesh1TextureL;

    @Shadow
    @Final
    private AssetAccessor<? extends SkinnedMesh> mesh2_main;

    @Shadow
    @Final
    private AssetAccessor<? extends SkinnedMesh> mesh1_main;

    @Shadow
    @Final
    private AssetAccessor<? extends SkinnedMesh> mesh2_off;

    @Shadow
    @Final
    private AssetAccessor<? extends SkinnedMesh> mesh1_off;

    @Unique
    private ItemStack efUchi$renderStack;

    @Unique
    private LivingEntityPatch<?> efUchi$renderPatch;

    // ------------------------------------------------------------ Tool_L (sheath) orientation fix
    // EFN's Yamato animations key Tool_L with an extra rotation, and the sheath model is authored
    // for that. Under any other animation the sheath points backwards, so undo it there.

    /** Axis (in Tool_L's local space) and angle used to flip the sheath. Change these if the result is off. */
    @Unique
    private static final Vec3f EF_UCHI$TOOL_L_FLIP_AXIS = Vec3f.Y_AXIS;
    @Unique
    private static final float EF_UCHI$TOOL_L_FLIP_DEGREES = 180.0F;
    @Unique
    private static final OpenMatrix4f EF_UCHI$TOOL_L_FLIP =
            OpenMatrix4f.createRotatorDeg(EF_UCHI$TOOL_L_FLIP_DEGREES, EF_UCHI$TOOL_L_FLIP_AXIS);

    /** Animation folder EFN (and this mod's sheath animation) keep Yamato animations in. */
    @Unique
    private static final String EF_UCHI$YAMATO_ANIM_FOLDER = "biped/yamato/";
    @Unique
    private static final String EF_UCHI$DODGE_ANIM_FOLDER = "biped/dodge/";
    @Unique
    private boolean efUchi$flipToolL;

    // Declared before efUchi$yamatoSoaring so it runs first at HEAD.
    @Inject(method = "renderItemInHand", at = @At("HEAD"))
    private void efUchi$captureStack(ItemStack stack, LivingEntityPatch<?> entitypatch, InteractionHand hand,
                                     OpenMatrix4f[] poses, MultiBufferSource buffer, PoseStack poseStack,
                                     int packedLight, float partialTicks, CallbackInfo ci) {
        this.efUchi$renderStack = stack;
        this.efUchi$renderPatch = entitypatch;
        this.efUchi$flipToolL = efUchi$shouldFlipToolL(entitypatch);
    }

    /** Flip Tool_L on a copy of the pose matrices, so nothing else rendering this armature is affected. */
    @Redirect(method = "renderItemInHand",
            at = @At(value = "INVOKE",
                    target = "Lyesman/epicfight/api/model/Armature;getPoseMatrices()[Lyesman/epicfight/api/utils/math/OpenMatrix4f;"))
    private OpenMatrix4f[] efUchi$flipSheath(Armature armature) {
        OpenMatrix4f[] mats = armature.getPoseMatrices();
        if (!this.efUchi$flipToolL || !(armature instanceof ToolHolderArmature tools)) return mats;

        int id = tools.leftToolJoint().getId();
        OpenMatrix4f[] copy = Arrays.copyOf(mats, mats.length);   // not mats.clone(): Mixin 0.8.5 crashes on array clone() in mixin code
        copy[id] = OpenMatrix4f.mul(mats[id], EF_UCHI$TOOL_L_FLIP, null);   // rotate in Tool_L's local space
        return copy;
    }

    /**
     * Finds the animation that is actually posing Tool_L right now (top-most visible layer whose
     * joint mask includes it, else the base layer), and flips unless it is a Yamato animation.
     */
    @Unique
    private static boolean efUchi$shouldFlipToolL(LivingEntityPatch<?> patch) {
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
    private static boolean efUchi$isYamatoAnimation(AssetAccessor<?> animation) {
        if (animation == null) return false;
        ResourceLocation id = animation.registryName();
        if (id == null) return false;
        boolean ourNamespace = "efn".equals(id.getNamespace())
                || EpicFightUchigatanaAdjustments.MODID.equals(id.getNamespace());   // includes YAMATO_SHEATH
        return ourNamespace && (id.getPath().startsWith(EF_UCHI$YAMATO_ANIM_FOLDER) || id.getPath().startsWith(EF_UCHI$DODGE_ANIM_FOLDER));
    }

    /**
     * EFN only draws the Yamato (mesh2) while one of its isUseMesh2 animations is playing.
     * Also draw it while the server says it is still out (after an attack / during the sheathing animation).
     */
    @Redirect(method = "renderItemInHand",
            at = @At(value = "INVOKE",
                    target = "Lcom/hm/efn/client/renderer/RenderYamato_DMC;isUseMesh2(Lyesman/epicfight/api/animation/types/DynamicAnimation;)Z"))
    private boolean efUchi$persistentUnsheath(DynamicAnimation animation) {
        ItemStack stack = this.efUchi$renderStack;
        LivingEntityPatch<?> patch = this.efUchi$renderPatch;
        this.efUchi$renderStack = null;   // don't hold references between frames
        this.efUchi$renderPatch = null;
        return isUseMesh2(animation) || YamatoSheathManager.shouldRenderUnsheathed(stack, patch, animation);
    }

    @Inject(method = "renderItemInHand", at = @At("HEAD"), cancellable = true)
    private void efUchi$yamatoSoaring(ItemStack stack, LivingEntityPatch<?> entitypatch, InteractionHand hand,
                                      OpenMatrix4f[] poses, MultiBufferSource buffer, PoseStack poseStack,
                                      int packedLight, float partialTicks, CallbackInfo ci) {
        if (entitypatch == null || hand != InteractionHand.MAIN_HAND) return;
        if (!SwordSoaringCompat.isFlying(entitypatch)) return;
        SkinnedMesh mesh = this.mesh1_main == null ? null : this.mesh1_main.get();   // the in-sheath model
        if (mesh == null) return;

        Armature armature = entitypatch.getArmature();
        poseStack.pushPose();
        armature.setPose(entitypatch.getAnimator().getPose(partialTicks));
        OpenMatrix4f[] mats = armature.getPoseMatrices();

        int leftId = -1;
        OpenMatrix4f originalLeft = null;
        if (armature instanceof ToolHolderArmature tools) {
            leftId = tools.leftToolJoint().getId();
            originalLeft = mats[leftId];
            mats[leftId] = mats[tools.rightToolJoint().getId()];   // Tool_L-bound vertices now follow Tool_R
        }
        try {
            if (this.mesh1Texture != null)
                mesh.draw(poseStack, buffer, RenderType.entityTranslucent(this.mesh1Texture), packedLight,
                        1.0F, 1.0F, 1.0F, 1.0F, OverlayTexture.NO_OVERLAY, armature, mats);
            if (this.mesh1TextureL != null)
                mesh.draw(poseStack, buffer, RenderType.entityTranslucentEmissive(this.mesh1TextureL), packedLight,
                        1.0F, 1.0F, 1.0F, 0.9F, OverlayTexture.NO_OVERLAY, armature, mats);
        } finally {
            if (originalLeft != null) mats[leftId] = originalLeft;   // don't leak the swap to other renderers
            poseStack.popPose();
        }
        ci.cancel();
    }
   
}