package net.kenji.ef_uchigatana_adjustments.mixins.compat.efn;

import com.hm.efn.animations.types.murasama.MurasamaLivingAnimation;
import com.hm.efn.animations.types.murasama.MurasamaMovementAnimation;
import com.hm.efn.gameasset.animations.EFNHfBladeAnimations;
import net.kenji.ef_uchigatana_adjustments.ConfigCommon;
import net.kenji.ef_uchigatana_adjustments.compat.EFNCompat;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import yesman.epicfight.api.animation.AnimationManager;
import yesman.epicfight.api.animation.property.AnimationEvent;
import yesman.epicfight.api.animation.property.AnimationProperty;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.gameasset.Armatures;

@Mixin(value = EFNHfBladeAnimations.class, remap = false)
public class MixinEFNHFBladeAnimations {

    @Unique private static final float SHEATH_EVENT_TIME = 0.60F;

    // Replace N with the real number (see below)
    @ModifyConstant(method = "lambda$build$24", constant = @Constant(floatValue = 1.0F))
    private static float efUchi$bladeInTime(float original) {
        if(!EFNCompat.EFNEvents.enabled())
            return original;

        return SHEATH_EVENT_TIME;
    }

    @ModifyConstant(method = "lambda$build$24", constant = @Constant(floatValue = 1.1F))
    private static float efUchi$sheathMeshTime(float original) {
        if(!EFNCompat.EFNEvents.enabled())
            return original;
        return SHEATH_EVENT_TIME;
    }
    @Redirect(
            method = "lambda$build$38", // the run_combat_2 factory lambda
            at = @At(value = "INVOKE",
                    target = "Lcom/hm/efn/animations/types/murasama/MurasamaMovementAnimation;addEvents([Lyesman/epicfight/api/animation/property/AnimationEvent;)Lyesman/epicfight/api/animation/types/StaticAnimation;")
    )
    private static StaticAnimation efUchi$skipRunCombat2Events(MurasamaMovementAnimation self, AnimationEvent<?, ?>[] events) {
        if (EFNCompat.EFNEvents.enabled()) {
            return self; // Yamato on: skip FIRE_AMBIENT + flame/smoke trails
        }
        return self.addEvents(events); // original behaviour
    }
}
