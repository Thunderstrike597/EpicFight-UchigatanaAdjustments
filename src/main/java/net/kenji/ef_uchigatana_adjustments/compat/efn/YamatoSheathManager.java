package net.kenji.ef_uchigatana_adjustments.compat.efn;

import com.hm.efn.gameasset.EFNAnimations;
import com.hm.efn.gameasset.animations.EFNYamatoAnimations;
import com.hm.efn.item.custom.YamatoItem;
import net.kenji.ef_uchigatana_adjustments.ConfigCommon;
import net.kenji.ef_uchigatana_adjustments.mixins.AccessorAnimationEvent;
import net.kenji.ef_uchigatana_adjustments.mixins.AccessorInTimeEvent;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import yesman.epicfight.api.animation.AnimationPlayer;
import yesman.epicfight.api.animation.property.AnimationEvent;
import yesman.epicfight.api.animation.property.AnimationProperty.StaticAnimationProperty;
import yesman.epicfight.api.animation.types.AttackAnimation;
import yesman.epicfight.api.animation.types.DynamicAnimation;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.api.asset.AssetAccessor;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Keeps EFN's Yamato drawn after an unsheathed attack, then plays a sheathing animation.
 *
 * State lives on the Yamato ItemStack ({@link #TAG_UNSHEATHED}) so it syncs to every client
 * (owner via the inventory menu, others via equipment sync). The renderer mixin reads it.
 *
 * Flow (server, every tick while the Yamato is in the main hand):
 *   1. An unsheathed attack (EFN's isUseMesh2 list) is playing -> flag ON,
 *      unless it has already passed EFN's own YAMATO_IN event (blade back in) -> flag OFF.
 *   2. Any other attack starts -> flag OFF (that attack renders the way EFN intends).
 *   3. Flag ON, not attacking, not in an action (dodge/stun...) -> play YAMATO_SHEATH.
 *   4. YAMATO_SHEATH's in-time event, or its end/interrupt event, -> flag OFF.
 */
public final class YamatoSheathManager {

    public static final String TAG_UNSHEATHED = "ef_uchi_yamato_unsheathed";

    /** If YAMATO_SHEATH hasn't started this many ticks after we requested it, give up and sheathe. */
    private static final int START_GRACE_TICKS = 5;

    private static final class State {
        boolean wasHolding;
        boolean requested;     // we asked the server animator to play YAMATO_SHEATH
        boolean sawSheathAnim; // and it actually started
        long requestTick;
        long idleSince = -1L;

        void reset() {
            this.requested = false;
            this.sawSheathAnim = false;
            this.idleSince = -1L;
        }
    }

    private static final Map<UUID, State> STATE = new HashMap<>();
    private static List<AssetAccessor<? extends StaticAnimation>> unsheathedAnims;

    // ---------------------------------------------------------------- server tick

    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (!(event.player instanceof ServerPlayer player)) return;

        ItemStack stack = player.getMainHandItem();
        State state = STATE.computeIfAbsent(player.getUUID(), k -> new State());

        if (!isYamato(stack)) {
            state.reset();
            state.wasHolding = false;
            return;
        }

        boolean justEquipped = !state.wasHolding;
        state.wasHolding = true;

        if (justEquipped || !ConfigCommon.EFN_YAMATO_PERSISTENT_UNSHEATH.get() || !player.isAlive()) {
            setUnsheathed(stack, false);   // swapping to the Yamato always starts sheathed, silently
            state.reset();
            return;
        }

        PlayerPatch<?> patch = EpicFightCapabilities.getPlayerPatch(player);
        if (patch == null) return;

        AssetAccessor<? extends StaticAnimation> current = currentRealAnimation(patch);
        if (current == null) return;

        // Rule 1: an unsheathed attack keeps the blade out...
        // ...unless the attack already sheathed it itself (EFN's YAMATO_IN time event).
        if (isUnsheathedAnimation(current)) {
            setUnsheathed(stack, !isPastYamatoIn(patch.getAnimator().getPlayerFor(null)));
            state.reset();
            return;
        }

        // Rule 1 (cont.): any other attack puts things back to EFN's normal behaviour.
        if (current.get() instanceof AttackAnimation) {
            setUnsheathed(stack, false);
            state.reset();
            return;
        }

        if (!isUnsheathed(stack)) {
            state.reset();
            return;
        }

        // ---- unsheathed and not attacking ----

        if (current.equals(YamatoSheathAnimations.YAMATO_SHEATH)) {
            state.sawSheathAnim = true;    // the time events take it from here
            return;
        }

        long now = player.level().getGameTime();

        if (state.requested) {
            // Rule 3 safety net: the sheath already ran and is gone, or it never started.
            // (ON_END_EVENTS normally handles this the moment it is interrupted.)
            if (state.sawSheathAnim || now - state.requestTick > START_GRACE_TICKS) {
                setUnsheathed(stack, false);
                state.reset();
            }
            return;
        }

        // Rule 2: don't cut into a dodge, stun, skill etc. Wait until the player is free.
        if (patch.getEntityState().inaction()) {
            state.idleSince = -1L;
            return;
        }

        if (state.idleSince < 0L) state.idleSince = now;
        if (now - state.idleSince < ConfigCommon.EFN_YAMATO_SHEATH_DELAY_TICKS.get()) return;

        patch.playAnimationSynchronized(YamatoSheathAnimations.YAMATO_SHEATH, 0.0F);
        state.requested = true;
        state.sawSheathAnim = false;
        state.requestTick = now;
    }

    /** Called from YAMATO_SHEATH's in-time event and its end event (server side). */
    public static void sheath(LivingEntityPatch<?> entitypatch) {
        if (entitypatch.getOriginal() instanceof ServerPlayer player) {
            ItemStack stack = player.getMainHandItem();
            if (isYamato(stack)) setUnsheathed(stack, false);
        }
    }

    public static void clearTracking(UUID id) {
        STATE.remove(id);
    }

    // ---------------------------------------------------------------- shared helpers (client + server)

    public static boolean isYamato(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() instanceof YamatoItem;
    }

    public static boolean isUnsheathed(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.getBoolean(TAG_UNSHEATHED);
    }

    /**
     * Used by the renderer, on top of EFN's own isUseMesh2 check.
     * Only a sheathed-style attack that is still in its locked phase overrides the flag
     * (avoids a one-tick flash while the server clears the tag). Anything the player can
     * move out of, e.g. an attack recovery cancelled by walking, keeps the blade drawn.
     */
    public static boolean shouldRenderUnsheathed(ItemStack stack, LivingEntityPatch<?> entitypatch, DynamicAnimation animation) {
        if (stack == null || !isUnsheathed(stack)) return false;
        if (!ConfigCommon.EFN_YAMATO_PERSISTENT_UNSHEATH.get()) return false;
        boolean lockedSheathedAttack = animation.getRealAnimation().get() instanceof AttackAnimation
                && entitypatch != null && entitypatch.getEntityState().inaction();
        return !lockedSheathedAttack;
    }

    // ---------------------------------------------------------------- EFN's own sheath point

    /** Animation -> time of its last YAMATO_IN event, or NaN if it has none. Thread-safe (integrated server + client). */
    private static final Map<AssetAccessor<?>, Float> YAMATO_IN_TIMES = new ConcurrentHashMap<>();

    /**
     * True if this player is in a drawn Yamato attack that has already passed EFN's
     * YAMATO_IN event, i.e. the attack animation put the blade back in by itself.
     */
    public static boolean isPastYamatoIn(AnimationPlayer player) {
        if (player == null || player.getAnimation() == null) return false;
        DynamicAnimation anim = player.getAnimation().get();
        if (anim == null || anim.isLinkAnimation()) return false;   // still transitioning in

        float time = yamatoInTime(anim.getRealAnimation());
        return !Float.isNaN(time) && player.getElapsedTime() >= time;
    }

    private static float yamatoInTime(AssetAccessor<? extends StaticAnimation> accessor) {
        return YAMATO_IN_TIMES.computeIfAbsent(accessor, key -> {
            float found = Float.NaN;
            List<AnimationEvent<?, ?>> events = accessor.get().getProperty(StaticAnimationProperty.TICK_EVENTS).orElse(null);
            if (events != null) {
                for (AnimationEvent<?, ?> event : events) {
                    if (event instanceof AnimationEvent.InTimeEvent<?>
                            && ((AccessorAnimationEvent) (Object) event).ef_uchi$getEvent() == EFNYamatoAnimations.YAMATO_IN) {
                        float t = ((AccessorInTimeEvent) (Object) event).ef_uchi$getTime();
                        found = Float.isNaN(found) ? t : Math.max(found, t);   // last sheath point wins
                    }
                }
            }
            return found;
        });
    }

    private static void setUnsheathed(ItemStack stack, boolean value) {
        if (value == isUnsheathed(stack)) return;   // only touch NBT on change, so we don't spam syncs
        if (value) {
            stack.getOrCreateTag().putBoolean(TAG_UNSHEATHED, true);
        } else {
            stack.removeTagKey(TAG_UNSHEATHED);       // also drops an empty tag, keeps stacks clean
        }
    }

    private static AssetAccessor<? extends StaticAnimation> currentRealAnimation(PlayerPatch<?> patch) {
        AnimationPlayer player = patch.getAnimator().getPlayerFor(null);
        if (player == null || player.getAnimation() == null) return null;
        DynamicAnimation anim = player.getAnimation().get();
        return anim == null ? null : anim.getRealAnimation();   // link animations resolve to their target
    }

    /** Same list as RenderYamato_DMC#isUseMesh2 (that class is client-only, so it is mirrored here). */
    public static boolean isUnsheathedAnimation(AssetAccessor<? extends StaticAnimation> anim) {
        if (unsheathedAnims == null) {
            unsheathedAnims = List.of(
                EFNYamatoAnimations.YAMATO_NORMAL_AUTO3,
                EFNYamatoAnimations.YAMATO_EXTEND_AUTO3,
                EFNYamatoAnimations.YAMATO_EXTEND_AUTO4,
                EFNYamatoAnimations.YAMATO_EXTEND_AUTO5,
                EFNYamatoAnimations.YAMATO_AERIALRAVE_AUTO1,
                EFNYamatoAnimations.YAMATO_AERIALRAVE_AUTO2,
                EFNYamatoAnimations.YAMATO_AERIALRAVE_AUTO3,
                EFNYamatoAnimations.YAMATO_DIVORCE_AUTO1,
                EFNYamatoAnimations.YAMATO_DIVORCE_AUTO2,
                EFNYamatoAnimations.YAMATO_DIVORCE_AUTO3,
                EFNYamatoAnimations.YAMATO_VOLCANOL_ALL,
                EFNYamatoAnimations.YAMATO_VOLCANOL_CHARGE,
                EFNYamatoAnimations.YAMATO_VOLCANOL,
                EFNYamatoAnimations.YAMATO_JUDEMENCUT,
                EFNYamatoAnimations.YAMATO_JUDEMENCUT_CHARGE,
                EFNYamatoAnimations.YAMATO_JUDEMENCUT_JUST,
                EFNYamatoAnimations.YAMATO_JUDEMENCUT_JUST_MOB,
                EFNYamatoAnimations.YAMATO_JUDEMENCUT_ALL,
                EFNYamatoAnimations.YAMATO_REPAIDSLASH,
                EFNYamatoAnimations.YAMATO_REPAIDSLASH_MOB,
                EFNYamatoAnimations.YAMATO_FLARECUT,
                EFNYamatoAnimations.YAMATO_FLARECUT_REPAID,
                EFNYamatoAnimations.YAMATO_FLARECUT_RISING,
                EFNYamatoAnimations.YAMATO_UPPERSLASH,
                EFNYamatoAnimations.YAMATO_UPPERSLASH_HOLD,
                EFNYamatoAnimations.YAMATO_DRIVE,
                EFNYamatoAnimations.YAMATO_DRIVE_MOB,
                EFNYamatoAnimations.YAMATO_STOMP,
                EFNYamatoAnimations.YAMATO_AIRFLUSH,
                EFNYamatoAnimations.YAMATO_HELMBREAKER,
                EFNYamatoAnimations.YAMATO_ORBIT_1,
                EFNYamatoAnimations.YAMATO_ORBIT_2,
                EFNAnimations.DMC5_V_JC
            );
        }
        for (AssetAccessor<? extends StaticAnimation> a : unsheathedAnims) {
            if (anim.equals(a)) return true;   // same comparison EFN uses
        }
        return false;
    }

    private YamatoSheathManager() {}
}
