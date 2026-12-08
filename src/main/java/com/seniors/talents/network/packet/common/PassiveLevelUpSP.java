package com.seniors.talents.network.packet.common;

import com.seniors.talents.common.capability.AptitudeCapability;
import com.seniors.talents.handler.HandlerLearnByDoing;
import com.seniors.talents.network.ServerNetworking;
import com.seniors.talents.network.packet.client.SyncAptitudeCapabilityCP;
import com.seniors.talents.registry.RegistryPassives;
import com.seniors.talents.registry.passive.Passive;

import java.util.function.Supplier;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

public class PassiveLevelUpSP {
    private final String passive;

    public PassiveLevelUpSP(Passive passive) {
        this.passive = passive.getName();
    }

    public PassiveLevelUpSP(FriendlyByteBuf buffer) {
        this.passive = buffer.readUtf();
    }

    public void toBytes(FriendlyByteBuf buffer) {
        buffer.writeUtf(this.passive);
    }

    public void handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();

            if (player != null) apply(player, this.passive);
        });
        context.setPacketHandled(true);
    }

    /**
     * Buys one level of a passive, if allowed. The client's button checks the same things, but a modified client can
     * send this packet anyway: a known passive, not at its max level (the XP would be taken for nothing, or the cost
     * lookup would run off the end of its array), the aptitude level the next passive level needs, and enough XP
     * levels. Returns whether it was bought (public for tests).
     */
    public static boolean apply(ServerPlayer player, String passiveName) {
        AptitudeCapability capability = AptitudeCapability.get(player);
        Passive passive = RegistryPassives.getPassive(passiveName);
        if (capability == null || passive == null) return false;   // unknown name from the client
        int level = passive.getLevel(player);
        if (level >= passive.getMaxLevel() || level >= passive.xpcosts.length) return false;
        if (capability.getAptitudeLevel(passive.aptitude) < passive.levelsRequired[level]) return false;
        int levelcost = passive.getLevelCost(level);
        if (player.experienceLevel < levelcost) return false;
        HandlerLearnByDoing.spendXpPoints(player, passive.getXPCost(level));   // buying a passive isn't magic XP
        capability.addPassiveLevel(passive, 1);
        SyncAptitudeCapabilityCP.send(player);
        return true;
    }

    public static void send(Passive passive) {
        ServerNetworking.sendToServer(new PassiveLevelUpSP(passive));
    }
}


