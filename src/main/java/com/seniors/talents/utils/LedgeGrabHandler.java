package com.seniors.talents.utils;

import com.seniors.talents.registry.RegistrySkills;
import com.seniors.talents.registry.RegistrySounds;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class LedgeGrabHandler {

	/**
	 * The client asked to grab a ledge. Everything the client checked is checked again here, since a modified client
	 * could send the packet anywhere mid-air to cancel fall damage: the skill unlocked and on, in the air, no water at
	 * the head, not used since last on the ground, and a ledge really in front of the player.
	 */
	public static void tryJump(ServerPlayer player) {
	    Level level = player.level();
	    if (player.isSpectator() || player.isCreative()) return;
	    if (player.onGround()) return; // only midair
	    if (player.getPersistentData().getBoolean("VaultUsed")) return;
	    if (!RegistrySkills.LEDGE_GRAB.get().isEnabled(player)) return;   // unlocked and toggled on
	    if (!level.getBlockState(player.blockPosition().above()).getFluidState().isEmpty()) return;
	    // the server sees the player a little behind the client, so also look a bit further ahead than the client does
	    if (!hasLedgeAhead(player, 0.75) && !hasLedgeAhead(player, 1.25)) return;
	    Vec3 current = player.getDeltaMovement();
	    player.setDeltaMovement(current.x, 0.5, current.z);
        player.hurtMarked = true;
        player.fallDistance = 0f;
        player.getPersistentData().putBoolean("VaultUsed", true);
        level.playSound(player, player.blockPosition(), RegistrySounds.LEDGE_GRAB.get(), SoundSource.PLAYERS);
	}

	/**
	 * A ledge {@code distance} blocks in front of the player's feet: a solid block there with room above it (the same
	 * test the client does before sending the packet).
	 */
	public static boolean hasLedgeAhead(Player player, double distance) {
		float yaw = (float) Math.toRadians(player.getYRot());
		Vec3 look = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
		BlockPos ahead = BlockPos.containing(player.position().add(0, 0.5, 0).add(look.scale(distance)));
		Level level = player.level();
		BlockState front = level.getBlockState(ahead);
		BlockState up = level.getBlockState(ahead.above());
		BlockState up2 = level.getBlockState(ahead.above(2));
		return !front.canBeReplaced() && front.isSolid()
				&& (up.canBeReplaced() || !up.isSolid())
				&& (up2.canBeReplaced() || !up2.isSolid());
	}

    public static void tickPlayer(ServerPlayer player) {
        if (player.onGround()) {
            player.getPersistentData().putBoolean("VaultUsed", false);
        }
    }
}
