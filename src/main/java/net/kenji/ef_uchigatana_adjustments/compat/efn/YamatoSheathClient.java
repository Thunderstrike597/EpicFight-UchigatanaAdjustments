package net.kenji.ef_uchigatana_adjustments.compat.efn;

import net.kenji.ef_uchigatana_adjustments.ConfigCommon;
import net.kenji.ef_uchigatana_adjustments.EpicFightUchigatanaAdjustments;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import yesman.epicfight.api.animation.AnimationPlayer;
import yesman.epicfight.api.animation.types.DynamicAnimation;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.api.asset.AssetAccessor;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;

/**
 * Starts the Yamato sheathing animation from the owning client.
 *
 * Why the client: Epic Fight lets you walk out of an attack's recovery, but that cancel
 * only happens in the client animator. The server keeps playing the full attack
 * (including EFN's built-in sheath tail), so a server-only trigger fires seconds late.
 * The client knows the moment the attack actually stopped, so it asks the server to play
 * YAMATO_SHEATH (playAnimationSynchronized from a LocalPlayerPatch sends the request;
 * the server plays it, replacing the attack it was still running, and syncs it back to everyone).
 *
 * The server keeps its own trigger in YamatoSheathManager as a fallback, and the
 * sheathed/unsheathed flag + time events stay server-authoritative.
 */
@Mod.EventBusSubscriber(modid = EpicFightUchigatanaAdjustments.MODID,
        bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class YamatoSheathClient {

    /** Flip to true to log what the client sees each time the state changes. */
    private static final boolean DEBUG = false;

    /** If the flag is still set this long after we asked, ask again (packet lost, etc.). */
    private static final int RETRY_TICKS = 20;

    private static boolean requested;
    /** The last drawn attack reached EFN's own YAMATO_IN, so there is nothing left to sheathe. */
    private static boolean sheathedByAttack;
    private static long requestTick;
    private static long idleSince = -1L;
    private static String lastDebug;

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !EpicFightUchigatanaAdjustments.EFN_LOADED) return;

        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.isPaused()) return;

        ItemStack stack = player.getMainHandItem();
        if (!YamatoSheathManager.isYamato(stack) || !ConfigCommon.EFN_YAMATO_PERSISTENT_UNSHEATH.get()) {
            sheathedByAttack = false;
            reset();
            return;
        }

        PlayerPatch<?> patch = EpicFightCapabilities.getPlayerPatch(player);
        if (patch == null) return;

        AnimationPlayer base = patch.getAnimator().getPlayerFor(null);
        if (base == null || base.getAnimation() == null) return;
        DynamicAnimation baseAnim = base.getAnimation().get();
        if (baseAnim == null) return;
        AssetAccessor<? extends StaticAnimation> current = baseAnim.getRealAnimation();

        boolean flag = YamatoSheathManager.isUnsheathed(stack);
        boolean drawnAttack = YamatoSheathManager.isUnsheathedAnimation(current);
        boolean sheathPlaying = patch.getAnimator().getPlayer(YamatoSheathAnimations.YAMATO_SHEATH).isPresent();
        boolean inaction = patch.getEntityState().inaction();

        if (DEBUG) {
            String line = "flag=" + flag + " base=" + current.registryName() + " drawnAttack=" + drawnAttack
                    + " pastYamatoIn=" + YamatoSheathManager.isPastYamatoIn(base) + " sheathPlaying=" + sheathPlaying + " inaction=" + inaction + " requested=" + requested;
            if (!line.equals(lastDebug)) {
                System.out.println("[ef_uchi yamato] " + line);
                lastDebug = line;
            }
        }

        if (drawnAttack) {              // still mid drawn-attack: (re)arm, remember if it sheathed itself
            sheathedByAttack = YamatoSheathManager.isPastYamatoIn(base);
            reset();
            return;
        }

        if (!flag) {                    // nothing to do (server confirmed sheathed)
            sheathedByAttack = false;
            reset();
            return;
        }

        // Walked out after the attack's own YAMATO_IN: the server is clearing the flag, don't sheathe twice.
        if (sheathedByAttack) return;

        if (sheathPlaying) return;      // the server-side time events will clear the flag

        long now = player.level().getGameTime();

        if (requested && now - requestTick < RETRY_TICKS) return;   // waiting for the flag to clear

        if (inaction) {                 // dodge, stun, a new attack's locked phase...
            idleSince = -1L;
            return;
        }

        if (idleSince < 0L) idleSince = now;
        if (now - idleSince < ConfigCommon.EFN_YAMATO_SHEATH_DELAY_TICKS.get()) return;

        patch.playAnimationSynchronized(YamatoSheathAnimations.YAMATO_SHEATH, 0.0F);
        requested = true;
        requestTick = now;
    }

    private static void reset() {
        requested = false;
        idleSince = -1L;
    }

    private YamatoSheathClient() {}
}
