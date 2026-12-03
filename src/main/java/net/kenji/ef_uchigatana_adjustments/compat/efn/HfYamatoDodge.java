package net.kenji.ef_uchigatana_adjustments.compat.efn;

import com.hm.efn.gameasset.EFNSKillDataKeys;
import com.hm.efn.gameasset.animations.EFNDodgeAnimations;
import net.kenji.ef_uchigatana_adjustments.compat.EFNCompat;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.registries.ForgeRegistries;
import yesman.epicfight.api.animation.AnimationManager;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.skill.SkillContainer;
import yesman.epicfight.skill.SkillDataKey;
import yesman.epicfight.skill.SkillDataManager;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;

/**
 * Yamato-style dodges for the HF Blade (used through EFN's MurasamaDodge skill).
 *
 * Index order matches EFN's own YamatoDodge: F, B, L, R, U, D.
 *
 * Air state lives in the dodge container's EFN JUMP_COUNT (MurasamaDodge already
 * resets it to 0 on landing, server and client):
 *   0          nothing used this airtime
 *   bit 1      Up-step used (ground or air)
 *   bit 2      air Down-step used
 *   bit 4      Up-step started on the ground and the player hasn't left the ground yet
 *              (stops MurasamaDodge's on-ground reset from clearing bit 1 on the launch tick)
 *  -1          a directional air step was used (MurasamaDodge.canExecute blocks all further dodges)
 */
public final class HfYamatoDodge {

    public static final int F = 0, B = 1, L = 2, R = 3, U = 4, D = 5, NONE = -1;
    public static final int UP_USED = 1, DOWN_USED = 2, PENDING_LIFTOFF = 4, AIR_SPENT = -1;

    /** Upward velocity for the Up-step (ground and air). */
    public static final double UP_LIFT = 0.5D;

    private static final ResourceLocation HF_BLADE = ResourceLocation.fromNamespaceAndPath("efn", "hf_blade");

    private HfYamatoDodge() {}

    /** True when the HF Blade is in the main hand and the Yamato option is on. */
    public static boolean isActive(Player player) {
        return player != null
                && HF_BLADE.equals(ForgeRegistries.ITEMS.getKey(player.getMainHandItem().getItem()))
                && EFNCompat.EFNEvents.hfYamatoEnabled() && player.getMainHandItem().getOrCreateTag().getInt("murasama_sheath") == 1;
    }

    @SuppressWarnings("unchecked")
    public static SkillDataKey<Integer> jumpKey() {
        return (SkillDataKey<Integer>) EFNSKillDataKeys.JUMP_COUNT.get();
    }

    /**
     * v: +1 forward / -1 back, h: +1 left / -1 right.
     * Same rules as EFN's YamatoDodge: no direction = Up, down while airborne = Down.
     */
    public static int chooseIndex(int v, int h, boolean airborne, int state) {
        if (airborne) {
            if (state == AIR_SPENT) return NONE;
            if (v < 0) return (state & DOWN_USED) == 0 ? D : NONE;
            if (v == 0 && h == 0) return (state & UP_USED) == 0 ? U : NONE;
        } else if (v == 0 && h == 0) {
            return U;
        }
        if (v == 0) return h > 0 ? L : R;
        return v > 0 ? F : B;
    }

    /** Budget after performing {@code idx}. A ground Up-step counts until the player lands again. */
    public static int consume(int idx, boolean airborne, int state) {
        if (!airborne) return idx == U ? (UP_USED | PENDING_LIFTOFF) : state;
        if (idx == U) return state | UP_USED;
        if (idx == D) return state | DOWN_USED;
        return AIR_SPENT;
    }

    /** Server tick: once the player is actually airborne, the ground Up-step no longer needs protecting. */
    public static int afterTick(boolean onGround, int state) {
        if (!onGround && state != AIR_SPENT && (state & PENDING_LIFTOFF) != 0) {
            return state & ~PENDING_LIFTOFF;
        }
        return state;
    }

    /** True while a ground Up-step is launching: skip MurasamaDodge's on-ground reset. */
    public static boolean blockGroundReset(int state) {
        return state != AIR_SPENT && (state & PENDING_LIFTOFF) != 0;
    }

    private static AnimationManager.AnimationAccessor<? extends StaticAnimation> animation(int idx) {
        return switch (idx) {
            case F -> EFNDodgeAnimations.YAMATO_STEP_F;
            case B -> EFNDodgeAnimations.YAMATO_STEP_B;
            case L -> EFNDodgeAnimations.YAMATO_STEP_L;
            case R -> EFNDodgeAnimations.YAMATO_STEP_R;
            case U -> EFNDodgeAnimations.YAMATO_STEP_U;
            case D -> EFNDodgeAnimations.YAMATO_STEP_D;
            default -> null;
        };
    }

    /**
     * Server side. Reads the same packet layout MurasamaDodge writes
     * (int, float, boolean, int, boolean, boolean), so a client/server config
     * mismatch can't desync the buffer.
     */
    public static void executeOnServer(SkillContainer container, FriendlyByteBuf buf) {
        ServerPlayerPatch patch = container.getServerExecutor();
        ServerPlayer player = patch.getOriginal();

        int idx = buf.readInt();
        float yaw = buf.readFloat();
        buf.readBoolean();                 // client airborne (server decides)
        buf.readInt();                     // client air state (server decides)
        buf.readBoolean();                 // unused
        boolean forwardDodge = buf.readBoolean();

        if (idx < F || idx > D) return;

        boolean airborne = !player.onGround();
        SkillDataManager data = container.getDataManager();
        int state = data.getDataValue(jumpKey());

        // Same corrections EFN's YamatoDodge makes on the server
        if (airborne && idx == B) idx = D;
        if (!airborne && idx == D) idx = B;

        if (airborne) {
            if (state == AIR_SPENT) return;
            if (idx == U && (state & UP_USED) != 0) return;
            if (idx == D && (state & DOWN_USED) != 0) return;
        }

        data.setData(jumpKey(), consume(idx, airborne, state));
        data.setDataSync(EFNSKillDataKeys.MURASAMA_FORWARD_DODGE.get(), forwardDodge);

        // Lift for the Up-step, on the ground as well as in the air
        if (idx == U) {
            player.setDeltaMovement(player.getDeltaMovement().x, UP_LIFT, player.getDeltaMovement().z);
            player.hurtMarked = true;
        }

        patch.playSound(SoundEvents.ENDERMAN_TELEPORT, 1.0F, 1.0F);
        patch.playAnimationSynchronized(animation(idx), 0.0F);
        patch.setModelYRot(yaw, true);
    }
}