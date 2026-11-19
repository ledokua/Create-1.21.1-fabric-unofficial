package com.simibubi.create.compat.tomsstorage;

import java.util.Map;
import java.util.WeakHashMap;

import com.simibubi.create.api.behaviour.interaction.MovingInteractionBehaviour;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.Contraption;
import com.tom.storagemod.Content;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;

/**
 * [Fabric port] Right-click on a Tom's storage terminal (or an Extended Drawers access point) on a moving contraption:
 * opens Tom's terminal over everything stored on that contraption. One terminal per block, shared by the players
 * looking at it, like a real one.
 */
public class TerminalInteraction extends MovingInteractionBehaviour {
	private static final Map<Contraption, Map<BlockPos, ContraptionTerminal>> TERMINALS = new WeakHashMap<>();

	@Override
	public boolean handlePlayerInteraction(Player player, InteractionHand activeHand, BlockPos localPos,
										   AbstractContraptionEntity contraptionEntity) {
		if (!(player instanceof ServerPlayer serverPlayer))
			return true; // client: send the click to the server
		if (player.isShiftKeyDown())
			return false;
		Contraption contraption = contraptionEntity.getContraption();
		StructureBlockInfo info = contraption.getBlocks().get(localPos);
		if (info == null)
			return false;
		ContraptionTerminal terminal = TERMINALS.computeIfAbsent(contraption, c -> new java.util.HashMap<>())
			.computeIfAbsent(localPos, pos -> new ContraptionTerminal(contraptionEntity, pos, settingsOf(info)));
		if (!terminal.canInteractWith(player, false))
			return false;
		serverPlayer.openMenu(terminal);
		return true;
	}

	/** Only a real storage terminal keeps sort/search settings in its data; the access point's data is Extended Drawers'. */
	private static CompoundTag settingsOf(StructureBlockInfo info) {
		return info.state().is(Content.terminal.get()) ? info.nbt() : null;
	}
}
