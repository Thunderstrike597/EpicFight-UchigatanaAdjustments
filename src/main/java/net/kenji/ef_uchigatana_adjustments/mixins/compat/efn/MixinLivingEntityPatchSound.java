package net.kenji.ef_uchigatana_adjustments.mixins.compat.efn;

import com.hm.efn.client.sound.EFNSounds;
import net.kenji.ef_uchigatana_adjustments.compat.EFNCompat;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import yesman.epicfight.gameasset.EpicFightSounds;
import yesman.epicfight.world.capabilities.entitypatch.HurtableEntityPatch;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

@Mixin(value = HurtableEntityPatch.class, remap = false)
public abstract class MixinLivingEntityPatchSound {

    @Unique
    private static final ResourceLocation EFUCHI$HF_BLADE = new ResourceLocation("efn", "hf_blade");

    @ModifyVariable(method = "playSound(Lnet/minecraft/sounds/SoundEvent;FFF)V",
                    at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private SoundEvent efUchi$swapSheathSound(SoundEvent sound) {
        if (sound != EpicFightSounds.SWORD_IN.get()) return sound;
        if (!EFNCompat.EFNEvents.hfYamatoEnabled()) return sound;

        LivingEntityPatch<?> self = (LivingEntityPatch<?>) (Object) this;
        ItemStack main = self.getOriginal().getMainHandItem();

        if (!EFUCHI$HF_BLADE.equals(ForgeRegistries.ITEMS.getKey(main.getItem()))) return sound;

        return EFNSounds.YAMATO_IN.get();
    }
}