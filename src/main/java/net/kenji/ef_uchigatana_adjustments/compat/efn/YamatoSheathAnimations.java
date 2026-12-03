package net.kenji.ef_uchigatana_adjustments.compat.efn;

import com.hm.efn.client.sound.EFNSounds;
import com.hm.efn.gameasset.animations.EFNYamatoAnimations;
import net.kenji.ef_uchigatana_adjustments.EpicFightUchigatanaAdjustments;
import yesman.epicfight.api.animation.AnimationManager;
import yesman.epicfight.api.animation.property.AnimationEvent;
import yesman.epicfight.api.animation.property.AnimationEvent.InTimeEvent;
import yesman.epicfight.api.animation.property.AnimationEvent.SimpleEvent;
import yesman.epicfight.api.animation.property.AnimationProperty.StaticAnimationProperty;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.gameasset.Animations;
import yesman.epicfight.gameasset.Armatures;
import yesman.epicfight.gameasset.EpicFightSounds;

/**
 * Animations added for the EFN Yamato persistent-unsheath feature.
 * Only registered when Epic Fight - Nightfall is loaded (see the main mod class).
 *
 * Animation file location:
 *   assets/ef_uchigatana_adjustments/animmodels/animations/biped/yamato/yamato_sheath.json
 */
public final class YamatoSheathAnimations {

    /**
     * Elapsed time in seconds at which the blade reaches the sheath.
     * Set this to match the frame in your animation where the Yamato goes in.
     */
    public static final float SHEATH_EVENT_TIME = 0.60F;

    public static AnimationManager.AnimationAccessor<StaticAnimation> YAMATO_SHEATH;

    public static void register(AnimationManager.AnimationRegistryEvent event) {
        event.newBuilder(EpicFightUchigatanaAdjustments.MODID, YamatoSheathAnimations::build);
    }

    private static void build(AnimationManager.AnimationBuilder builder) {

        YAMATO_SHEATH = builder.nextAccessor("biped/yamato/yamato_sheath", (accessor) ->
                new StaticAnimation(0.1F, false, accessor, Armatures.BIPED)
                        // Rule 2: the in-time event is what actually sheathes the Yamato.
                        .addEvents(
                                InTimeEvent.create(SHEATH_EVENT_TIME, (entitypatch, animation, params) ->
                                        YamatoSheathManager.sheath(entitypatch), AnimationEvent.Side.SERVER),
                                InTimeEvent.create(SHEATH_EVENT_TIME, Animations.ReusableSources.PLAY_SOUND, AnimationEvent.Side.CLIENT)
                                        .params(EFNSounds.YAMATO_IN.get())
                        )
                        // Rule 3: fires when the animation ends OR is interrupted (dodge, hit, jump, new attack...),
                        // so the Yamato is always sheathed afterwards, even if the in-time event never ran.
                        .addEvents(StaticAnimationProperty.ON_END_EVENTS,
                                SimpleEvent.create((entitypatch, animation, params) ->
                                        YamatoSheathManager.sheath(entitypatch), AnimationEvent.Side.SERVER))
        );

    }

    private YamatoSheathAnimations() {}
}
