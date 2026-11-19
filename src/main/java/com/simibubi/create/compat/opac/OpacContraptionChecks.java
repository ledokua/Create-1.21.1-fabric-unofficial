package com.simibubi.create.compat.opac;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;

import xaero.pac.common.server.core.ServerCore;

/**
 * [Fabric port] Open Parties and Claims checks for this port's own contraption packets. Only reached when
 * {@link OpacCreateSupport#enabled()}, so OPAC's classes load only when it is installed.
 */
public final class OpacContraptionChecks {
	private OpacContraptionChecks() {}

	/** The same check OPAC applies to Create's contraption interaction packet (a click on a block of a contraption). */
	public static boolean interactionAllowed(int contraptionEntityId, BlockPos localPos, ServerPlayer player) {
		return ServerCore.isCreateContraptionInteractionPacketAllowed(contraptionEntityId, InteractionHand.MAIN_HAND, localPos, player);
	}
}
