package net.kenji.ef_uchigatana_adjustments.mixins.compat.efn;

import com.hm.efn.registries.EFNItem;
import net.kenji.ef_uchigatana_adjustments.compat.EFNCompat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(value = EFNItem.class, remap = false)
public class MixinEFNItem {

    @ModifyConstant(method = "lambda$static$29", constant = @Constant(intValue = 9))
    private static int efUchi$newHfBladeDamage(int original) {
        if(!EFNCompat.EFNEvents.hfYamatoEnabled())
            return original;
        return 2;
    }

}
