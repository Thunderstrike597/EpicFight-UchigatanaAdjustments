package net.kenji.ef_uchigatana_adjustments.compat.efn;

import com.hm.efn.animations.types.murasama.MurasamaAnimationUtils;
import com.hm.efn.animations.types.murasama.MurasamaAttackAnimation;
import com.hm.efn.animations.types.murasama.MurasamaPhase;
import com.hm.efn.client.sound.EFNSounds;
import com.hm.efn.gameasset.animations.EFNHfBladeAnimations;
import com.hm.efn.gameasset.animations.EFNStunAnimations;
import com.merlin204.avalon.util.AvalonEventUtils;
import net.kenji.ef_uchigatana_adjustments.EpicFightUchigatanaAdjustments;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.InteractionHand;
import yesman.epicfight.api.animation.AnimationManager;
import yesman.epicfight.api.animation.property.AnimationEvent;
import yesman.epicfight.api.animation.property.AnimationEvent.InTimeEvent;
import yesman.epicfight.api.animation.property.AnimationEvent.SimpleEvent;
import yesman.epicfight.api.animation.property.AnimationProperty;
import yesman.epicfight.api.animation.property.AnimationProperty.StaticAnimationProperty;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.api.collider.Collider;
import yesman.epicfight.gameasset.Animations;
import yesman.epicfight.gameasset.Armatures;
import yesman.epicfight.gameasset.EpicFightSounds;
import yesman.epicfight.model.armature.HumanoidArmature;
import yesman.epicfight.world.damagesource.StunType;

/**
 * Animations added for the EFN Yamato persistent-unsheath feature.
 * Only registered when Epic Fight - Nightfall is loaded (see the main mod class).
 *
 * Animation file location:
 *   assets/ef_uchigatana_adjustments/animmodels/animations/biped/yamato/yamato_sheath.json
 */
public final class EFNCompatAnimations {

    /**
     * Elapsed time in seconds at which the blade reaches the sheath.
     * Set this to match the frame in your animation where the Yamato goes in.
     */
    public static final float SHEATH_EVENT_TIME = 0.60F;

    public static AnimationManager.AnimationAccessor<StaticAnimation> YAMATO_SHEATH;
    public static AnimationManager.AnimationAccessor<MurasamaAttackAnimation> HF_BLADE_Y_ALT;

    public static void register(AnimationManager.AnimationRegistryEvent event) {
        event.newBuilder(EpicFightUchigatanaAdjustments.MODID, EFNCompatAnimations::build);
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
        HF_BLADE_Y_ALT = builder.nextAccessor("biped/hf_blade/skill/hf_blade_y_alt", ( accessor) -> (new MurasamaAttackAnimation(0.1F, accessor, Armatures.BIPED, 1.0F, 1.0F, new MurasamaPhase[]{MurasamaAnimationUtils.createCustomStunPhase(28, 46, 50, InteractionHand.MAIN_HAND, 1.0F, 1.0F, ((HumanoidArmature)Armatures.BIPED.get()).toolR, (Collider)null, EFNStunAnimations.BIPED_HIT_GROUND_L0, EFNStunAnimations.BIPED_HIT_GROUND_L0)})).addProperty(AnimationProperty.AttackPhaseProperty.HIT_SOUND, (SoundEvent)EpicFightSounds.BLADE_RUSH_FINISHER.get()).addProperty(AnimationProperty.AttackPhaseProperty.SWING_SOUND, (SoundEvent)EpicFightSounds.WHOOSH_SHARP.get()).addProperty(AnimationProperty.AttackPhaseProperty.STUN_TYPE, StunType.HOLD).addProperty(AnimationProperty.AttackAnimationProperty.EXTRA_COLLIDERS, 2).addProperty(StaticAnimationProperty.PLAY_SPEED_MODIFIER, (AnimationProperty.PlaybackSpeedModifier)(dynamicAnimation, livingEntityPatch, v, v1, v2) -> dynamicAnimation.isLinkAnimation() ? 1.0F : 1.05F).addEvents(new AnimationEvent[]{AvalonEventUtils.simpleCameraShake(33, 5, 2.0F, 2.0F, 3.0F), InTimeEvent.create(0.26F, EFNHfBladeAnimations.BLADE_IN, AnimationEvent.Side.BOTH), InTimeEvent.create(0.553F, EFNHfBladeAnimations.BLADE_OUT, AnimationEvent.Side.LOCAL_CLIENT)}));


    }

    private EFNCompatAnimations() {}
}
