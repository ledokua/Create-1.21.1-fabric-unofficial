package com.simibubi.create.compat.extendeddrawers;

import com.simibubi.create.AllPackets;
import com.simibubi.create.api.contraption.storage.item.MountedItemStorage;
import com.simibubi.create.compat.opac.OpacCreateSupport;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;

import io.netty.buffer.ByteBuf;
import net.createmod.catnip.codecs.stream.CatnipStreamCodecs;
import net.createmod.catnip.net.base.ServerboundPacketPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * [Fabric port] A right- or left-click on a drawer front riding a contraption (client side:
 * {@link ExtendedDrawersClientCompat}), with where on the block it hit, in contraption coordinates. Same entity reach and
 * claim checks as Create's {@code ContraptionInteractionPacket}; {@link DrawerContraptionClicks} checks the hit itself.
 * Holds no Extended Drawers types, so it registers whether or not the mod is installed.
 */
public record ContraptionDrawerClickPacket(int target, BlockPos localPos, Vec3 localHit, Direction face, boolean use)
	implements ServerboundPacketPayload {
	public static final StreamCodec<ByteBuf, ContraptionDrawerClickPacket> STREAM_CODEC = StreamCodec.composite(
		ByteBufCodecs.INT, ContraptionDrawerClickPacket::target,
		BlockPos.STREAM_CODEC, ContraptionDrawerClickPacket::localPos,
		CatnipStreamCodecs.VEC3, ContraptionDrawerClickPacket::localHit,
		Direction.STREAM_CODEC, ContraptionDrawerClickPacket::face,
		ByteBufCodecs.BOOL, ContraptionDrawerClickPacket::use,
		ContraptionDrawerClickPacket::new
	);

	@Override
	public PacketTypeProvider getTypeProvider() {
		return AllPackets.CONTRAPTION_DRAWER_CLICK;
	}

	@Override
	public void handle(ServerPlayer sender) {
		if (sender == null || sender.isSpectator())
			return;
		Entity entity = sender.level().getEntity(target);
		if (!(entity instanceof AbstractContraptionEntity contraptionEntity) || contraptionEntity.getContraption() == null)
			return;
		AABB bb = contraptionEntity.getBoundingBox();
		double d = sender.getAttributeValue(Attributes.BLOCK_INTERACTION_RANGE) + 10 + Math.max(bb.getXsize(), bb.getYsize());
		if (!sender.hasLineOfSight(entity))
			d -= 3;
		if (sender.distanceToSqr(entity) > d * d)
			return;
		if (!contraptionEntity.getContraption().getStorage().isInitialized())
			return;
		// a block of this contraption holding a mounted drawer, before the claim check (OPAC expects a real block there)
		StructureBlockInfo info = contraptionEntity.getContraption().getBlocks().get(localPos);
		MountedItemStorage storage = contraptionEntity.getContraption().getStorage().getAllItemStorages().get(localPos);
		if (info == null || !(storage instanceof DrawerMountedStorage drawer))
			return;
		if (OpacCreateSupport.enabled() && !com.simibubi.create.compat.opac.OpacContraptionChecks.interactionAllowed(target, localPos, sender))
			return;
		if (drawer.handleClick(sender, contraptionEntity, info, localHit, face, use))
			sender.swing(InteractionHand.MAIN_HAND, true);
	}
}
