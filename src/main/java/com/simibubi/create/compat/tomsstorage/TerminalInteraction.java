package com.simibubi.create.compat.tomsstorage;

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
 * opens Tom's terminal over everything stored on that contraption. Each opening gets its own terminal, held only by
 * that player's menu (settings are shared through the terminal block's data), so nothing outlives the contraption.
 */
public class TerminalInteraction extends MovingInteractionBehaviour {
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
		ContraptionTerminal terminal = new ContraptionTerminal(contraptionEntity, localPos, settingsOf(info));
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
