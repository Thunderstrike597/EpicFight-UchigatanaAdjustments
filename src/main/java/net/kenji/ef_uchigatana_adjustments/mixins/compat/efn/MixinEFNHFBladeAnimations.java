package net.kenji.ef_uchigatana_adjustments.mixins.compat.efn;

import com.hm.efn.animations.types.murasama.MurasamaMovementAnimation;
import com.hm.efn.gameasset.animations.EFNHfBladeAnimations;
import net.kenji.ef_uchigatana_adjustments.compat.EFNCompat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.*;
import yesman.epicfight.api.animation.property.AnimationEvent;
import yesman.epicfight.api.animation.types.StaticAnimation;

@Mixin(value = EFNHfBladeAnimations.class, remap = false)
public class MixinEFNHFBladeAnimations {

    @Unique private static final float SHEATH_EVENT_TIME = 0.60F;
    @Unique private static final float SHEATH_IN_TIME = 0.665F;


    // Replace N with the real number (see below)
    @ModifyConstant(method = "lambda$build$24", constant = @Constant(floatValue = 1.0F))
    private static float efUchi$bladeInTime(float original) {
        if(!EFNCompat.EFNEvents.hfYamatoEnabled())
            return original;

        return SHEATH_EVENT_TIME;
    }

    @ModifyConstant(method = "lambda$build$24", constant = @Constant(floatValue = 1.1F))
    private static float efUchi$sheathMeshTime(float original) {
        if(!EFNCompat.EFNEvents.hfYamatoEnabled())
            return original;
        return SHEATH_EVENT_TIME;
    }
    @ModifyConstant(method = "lambda$build$22", constant = @Constant(floatValue = 0.15F))
    private static float efUchi$sheathOutTime(float original) {
        if(!EFNCompat.EFNEvents.hfYamatoEnabled())
            return original;
        return 0.8F;
    }
    @ModifyConstant(method = "lambda$build$23", constant = @Constant(floatValue = 0.9F))
    private static float efUchi$sheathInTime(float original) {
        if(!EFNCompat.EFNEvents.hfYamatoEnabled())
            return original;
        return SHEATH_IN_TIME;
    }
    @ModifyConstant(method = "lambda$build$23", constant = @Constant(floatValue = 0.8F))
    private static float efUchi$sheathInSoundTime(float original) {
        if(!EFNCompat.EFNEvents.hfYamatoEnabled())
            return original;
        return SHEATH_IN_TIME;
    }

    @Redirect(
            method = "lambda$build$38", // the run_combat_2 factory lambda
            at = @At(value = "INVOKE",
                    target = "Lcom/hm/efn/animations/types/murasama/MurasamaMovementAnimation;addEvents([Lyesman/epicfight/api/animation/property/AnimationEvent;)Lyesman/epicfight/api/animation/types/StaticAnimation;")
    )
    private static StaticAnimation efUchi$skipRunCombat2Events(MurasamaMovementAnimation self, AnimationEvent<?, ?>[] events) {
        if (EFNCompat.EFNEvents.hfYamatoEnabled()) {
            return self; // Yamato on: skip FIRE_AMBIENT + flame/smoke trails
        }
        return self.addEvents(events); // original behaviour
    }


}
