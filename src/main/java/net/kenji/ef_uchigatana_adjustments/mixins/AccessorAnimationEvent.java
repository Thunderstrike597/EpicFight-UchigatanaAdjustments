package net.kenji.ef_uchigatana_adjustments.mixins;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import yesman.epicfight.api.animation.property.AnimationEvent;

/** Read the wrapped event of an Epic Fight AnimationEvent (used to find EFN's YAMATO_IN). */
@Mixin(value = AnimationEvent.class, remap = false)
public interface AccessorAnimationEvent {
    @Accessor("event")
    AnimationEvent.Event<?, ?, ?, ?, ?, ?, ?, ?, ?, ?> ef_uchi$getEvent();
}
