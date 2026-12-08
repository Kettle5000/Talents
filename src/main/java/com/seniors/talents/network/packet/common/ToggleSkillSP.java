package com.seniors.talents.network.packet.common;

import com.seniors.talents.common.capability.AptitudeCapability;
import com.seniors.talents.network.ServerNetworking;
import com.seniors.talents.network.packet.client.SyncAptitudeCapabilityCP;
import com.seniors.talents.registry.RegistrySkills;
import com.seniors.talents.registry.skills.Skill;

import java.util.function.Supplier;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

public class ToggleSkillSP {
    private final String skill;
    private final boolean toggle;

    public ToggleSkillSP(Skill skill, boolean toggle) {
        this.skill = skill.getName();
        this.toggle = toggle;
    }

    public ToggleSkillSP(FriendlyByteBuf buffer) {
        this.skill = buffer.readUtf();
        this.toggle = buffer.readBoolean();
    }

    public void toBytes(FriendlyByteBuf buffer) {
        buffer.writeUtf(this.skill);
        buffer.writeBoolean(this.toggle);
    }

    public void handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();

            if (player != null) apply(player, this.skill, this.toggle);
        });
        context.setPacketHandled(true);
    }

    /**
     * Sets a skill on or off as the client asked. Turning one on needs the skill unlocked (its aptitude at the
     * required level), which only the client's button checked before. The requested state is set rather than the
     * current one flipped, so two quick clicks can't leave the server and the screen out of step. Returns whether
     * anything was set (public for tests).
     */
    public static boolean apply(ServerPlayer player, String skillName, boolean on) {
        AptitudeCapability capability = AptitudeCapability.get(player);
        Skill skill = RegistrySkills.getSkill(skillName);
        if (capability == null || skill == null) return false;   // unknown name from the client
        if (on && !skill.getToggle(player)) return false;        // still locked
        capability.setToggleSkill(skill, on);
        SyncAptitudeCapabilityCP.send(player);
        return true;
    }

    public static void send(Skill skill, boolean toggle) {
        ServerNetworking.sendToServer(new ToggleSkillSP(skill, toggle));
    }
}


