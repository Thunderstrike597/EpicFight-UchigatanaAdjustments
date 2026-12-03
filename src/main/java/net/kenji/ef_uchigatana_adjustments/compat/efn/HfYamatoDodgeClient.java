package net.kenji.ef_uchigatana_adjustments.compat.efn;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch;
import yesman.epicfight.network.client.CPSkillRequest;
import yesman.epicfight.skill.SkillContainer;
import yesman.epicfight.skill.SkillDataManager;

import static net.kenji.ef_uchigatana_adjustments.compat.efn.HfYamatoDodge.*;

/** Client half: reads input and builds the dodge request (kept separate so servers never load client classes). */
@OnlyIn(Dist.CLIENT)
public final class HfYamatoDodgeClient {

    private HfYamatoDodgeClient() {}

    public static Object buildPacket(SkillContainer container) {
        LocalPlayerPatch patch = container.getClientExecutor();
        LocalPlayer player = patch.getOriginal();
        Input input = player.input;

        // Same input refresh EFN's dodges do
        float sneak = Mth.clamp(0.3F + EnchantmentHelper.getSneakingSpeedBonus(player), 0.0F, 1.0F);
        input.tick(false, sneak);

        int v = (input.up ? 1 : 0) + (input.down ? -1 : 0);
        int h = (input.left ? 1 : 0) + (input.right ? -1 : 0);

        float camYaw = Minecraft.getInstance().gameRenderer.getMainCamera().getYRot();
        float moveYaw = camYaw - (90 * h * (1 - Math.abs(v)) + 45 * v * h);
        boolean airborne = !player.onGround();

        SkillDataManager data = container.getDataManager();
        int state = data.getDataValue(jumpKey());

        int idx = chooseIndex(v, h, airborne, state);
        float yaw = (idx == F || idx == B) ? moveYaw : camYaw;

        // Mirror the server's budget locally so canExecute/the next choice agree
        if (idx != NONE) {
            data.setData(jumpKey(), consume(idx, airborne, state));
        }

        // Same layout as MurasamaDodge: int, float, boolean, int, boolean, boolean
        CPSkillRequest request = new CPSkillRequest(container.getSlot());
        request.getBuffer().writeInt(idx);
        request.getBuffer().writeFloat(yaw);
        request.getBuffer().writeBoolean(airborne);
        request.getBuffer().writeInt(state);
        request.getBuffer().writeBoolean(false);
        request.getBuffer().writeBoolean(v > 0 && h == 0); // MURASAMA_FORWARD_DODGE
        return request;
    }
}