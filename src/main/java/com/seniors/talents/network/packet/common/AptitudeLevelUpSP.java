package com.seniors.talents.network.packet.common;

import com.seniors.talents.common.capability.AptitudeCapability;
import com.seniors.talents.handler.HandlerCommonConfig;
import com.seniors.talents.handler.HandlerLearnByDoing;
import com.seniors.talents.integration.KubeJSIntegration;
import com.seniors.talents.network.ServerNetworking;
import com.seniors.talents.network.packet.client.SyncAptitudeCapabilityCP;
import com.seniors.talents.registry.RegistryAptitudes;
import com.seniors.talents.registry.aptitude.Aptitude;
import com.seniors.talents.Talents;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class AptitudeLevelUpSP {
    private final String aptitude;

    public AptitudeLevelUpSP(Aptitude aptitude) {
        this.aptitude = aptitude.getName();
    }

    public AptitudeLevelUpSP(FriendlyByteBuf buffer) {
        this.aptitude = buffer.readUtf();
    }

    public void toBytes(FriendlyByteBuf buffer) {
        buffer.writeUtf(this.aptitude);
    }

    public void handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player != null) apply(player, this.aptitude);
        });
        context.setPacketHandled(true);
    }

    /**
     * Buys one level of an aptitude for the player, if they're allowed to. Every check the level-up button does on
     * the client is repeated here, since a modified client can send this packet whenever it likes: a known aptitude,
     * below the max level, below the global level limit, buyable with learn by doing, enough real XP, and not
     * cancelled by a KubeJS script. Returns whether the level was bought (public for tests).
     */
    public static boolean apply(ServerPlayer player, String aptitudeName) {
        AptitudeCapability capability = AptitudeCapability.get(player);
        Aptitude aptitudePlayer = RegistryAptitudes.getAptitude(aptitudeName);
        if (capability == null || aptitudePlayer == null) return false;   // unknown name from the client
        HandlerCommonConfig config = HandlerCommonConfig.HANDLER.instance();
        int aptitudeLevel = capability.getAptitudeLevel(aptitudePlayer);
        // at the max level the XP would be taken for nothing (addAptitudeLevel clamps)
        if (aptitudeLevel >= config.aptitudeMaxLevel) return false;
        if (capability.getGlobalLevel() >= config.playersMaxGlobalLevel) return false;
        // with learn by doing, levels above learnByDoingMaxBoughtLevel only come from what the player does
        if (!HandlerLearnByDoing.canBuyLevel(player, aptitudeLevel)) return false;   // creative can always buy

        // the player's real XP: totalExperience isn't lowered when levels are spent on enchanting or anvils, so it
        // only ever grows and can't be trusted here
        int requiredPoints = requiredPoints(aptitudeLevel);
        if (!player.isCreative() && requiredPoints > getPlayerXP(player)) {
            Talents.getLOGGER().info("Received level up packet without the required EXP needed to level up, skipping packet...");
            return false;
        }
        // KubeJS scripts can cancel a level up; the client asks too, but only the server's answer counts
        if (KubeJSIntegration.isModLoaded() && new KubeJSIntegration().postLevelUpEvent(player, aptitudePlayer)) return false;

        capability.addAptitudeLevel(aptitudePlayer, 1);
        if (!player.isCreative()) addPlayerXP(player, -requiredPoints);
        SyncAptitudeCapabilityCP.send(player);
        return true;
    }

    public static int getPlayerXP(Player player) {
        return (int)(getExperienceForLevel(player.experienceLevel) + (player.experienceProgress * player.getXpNeededForNextLevel()));
    }

    public static int xpBarCap(int level) {
        if (level >= 30)
            return 112 + (level - 30) * 9;

        if (level >= 15)
            return 37 + (level - 15) * 5;

        return 7 + level * 2;
    }

    public static void addPlayerXP(Player player, int amount) {
        int experience = Math.max(0, getPlayerXP(player) + amount);   // never below 0 XP
        player.totalExperience = experience;
        player.experienceLevel = getLevelForExperience(experience);
        int expForLevel = getExperienceForLevel(player.experienceLevel);
        player.experienceProgress = (experience - expForLevel) / (float)player.getXpNeededForNextLevel();
    }

    public static int getLevelForExperience(int targetXp) {
        int level = 0;
        while (true) {
            final int xpToNextLevel = xpBarCap(level);
            if (targetXp < xpToNextLevel) return level;
            level++;
            targetXp -= xpToNextLevel;
        }
    }

    public static int requiredPoints(int aptitudeLevel) {
        return getExperienceForLevel(aptitudeLevel + HandlerCommonConfig.HANDLER.instance().aptitudeFirstCostLevel - 1);
    }

    public static int requiredExperienceLevels(int aptitudeLevel) {
        return aptitudeLevel + HandlerCommonConfig.HANDLER.instance().aptitudeFirstCostLevel - 1;
    }

    public static int getExperienceForLevel(int level) {
        if (level == 0) return 0;
        if (level <= 15) return sum(level, 7, 2);
        if (level <= 30) return 315 + sum(level - 15, 37, 5);
        return 1395 + sum(level - 30, 112, 9);
    }

    private static int sum(int n, int a0, int d) {
        return n * (2 * a0 + (n - 1) * d) / 2;
    }

    public static void send(Aptitude aptitude) {
        ServerNetworking.sendToServer(new AptitudeLevelUpSP(aptitude));
    }
}


