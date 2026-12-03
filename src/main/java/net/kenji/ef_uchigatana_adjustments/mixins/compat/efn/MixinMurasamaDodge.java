package net.kenji.ef_uchigatana_adjustments.mixins.compat.efn;

import com.hm.efn.skill.dodge.MurasamaDodge;
import net.kenji.ef_uchigatana_adjustments.compat.efn.HfYamatoDodge;
import net.kenji.ef_uchigatana_adjustments.compat.efn.HfYamatoDodgeClient;
import net.minecraft.network.FriendlyByteBuf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import yesman.epicfight.skill.SkillContainer;
import yesman.epicfight.skill.SkillDataKey;
import yesman.epicfight.skill.SkillDataManager;

/**
 * EFN's MurasamaDodge handles both the Murasama and the HF Blade.
 * While the HF Blade is held with the Yamato option on, swap in the Yamato steps + Up/Down logic.
 * The registered skill and its animation list are left untouched.
 */
@Mixin(value = MurasamaDodge.class, remap = false)
public abstract class MixinMurasamaDodge {

    @Inject(method = "getExecutionPacket", at = @At("HEAD"), cancellable = true)
    private void efUchi$yamatoPacket(SkillContainer container, FriendlyByteBuf buf, CallbackInfoReturnable<Object> cir) {
        if (HfYamatoDodge.isActive(container.getExecutor().getOriginal())) {
            cir.setReturnValue(HfYamatoDodgeClient.buildPacket(container));
        }
    }

    @Inject(method = "executeOnServer", at = @At("HEAD"), cancellable = true)
    private void efUchi$yamatoExecute(SkillContainer container, FriendlyByteBuf buf, CallbackInfo ci) {
        if (HfYamatoDodge.isActive(container.getServerExecutor().getOriginal())) {
            HfYamatoDodge.executeOnServer(container, buf);
            ci.cancel();
        }
    }

    /** Server: clear the lift-off flag once the player has left the ground. */
    @Inject(method = "updateContainer", at = @At("HEAD"))
    private void efUchi$trackLiftoff(SkillContainer container, CallbackInfo ci) {
        if (container.getExecutor().isLogicalClient()) return;
        SkillDataManager data = container.getDataManager();
        if (!data.hasData(HfYamatoDodge.jumpKey())) return;

        int state = data.getDataValue(HfYamatoDodge.jumpKey());
        int updated = HfYamatoDodge.afterTick(container.getServerExecutor().getOriginal().onGround(), state);
        if (updated != state) data.setData(HfYamatoDodge.jumpKey(), updated);
    }

    /** Server: MurasamaDodge resets the air budget every tick on the ground; skip that during a ground Up-step launch. */
    @Redirect(method = "updateContainer",
            at = @At(value = "INVOKE",
                    target = "Lyesman/epicfight/skill/SkillDataManager;setData(Lyesman/epicfight/skill/SkillDataKey;Ljava/lang/Object;)V"))
    private void efUchi$keepUpUsedDuringLiftoff(SkillDataManager data, SkillDataKey<?> key, Object value) {
        if (key == HfYamatoDodge.jumpKey() && HfYamatoDodge.blockGroundReset(data.getDataValue(HfYamatoDodge.jumpKey()))) {
            return;
        }
        efUchi$setData(data, key, value);
    }

    @Unique
    @SuppressWarnings("unchecked")
    private static <T> void efUchi$setData(SkillDataManager data, SkillDataKey<T> key, Object value) {
        data.setData(key, (T) value);
    }
}