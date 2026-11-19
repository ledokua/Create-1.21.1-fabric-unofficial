package com.simibubi.create.compat.extendeddrawers;

import java.lang.ref.WeakReference;

import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.ContraptionHandler;
import com.simibubi.create.content.contraptions.ContraptionHandlerClient;
import com.simibubi.create.foundation.event.bus.CreateEventBus;
import com.simibubi.create.foundation.event.bus.EventPriority;
import com.simibubi.create.foundation.event.client.InputEvent;

import net.createmod.catnip.data.Couple;
import net.createmod.catnip.platform.CatnipServices;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * [Fabric port] Client half of the drawer clicks on contraptions: a right- or left-click on a drawer front riding a
 * contraption is sent as {@link ContraptionDrawerClickPacket}, with the hit position, instead of Create's contraption
 * interaction (right-click) or an attack on the contraption entity (left-click).
 */
public final class ExtendedDrawersClientCompat {
	private ExtendedDrawersClientCompat() {}

	public static void init() {
		CreateEventBus.BUS.addListener(EventPriority.HIGH, false, InputEvent.InteractionKeyMappingTriggered.class,
			ExtendedDrawersClientCompat::onClick);
	}

	private static void onClick(InputEvent.InteractionKeyMappingTriggered event) {
		if (!event.isAttack() && !event.isUseItem())
			return;
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		if (player == null || player.isSpectator() || mc.level == null || mc.screen != null)
			return;
		Couple<Vec3> ray = ContraptionHandlerClient.getRayInputs(player);
		Vec3 origin = ray.getFirst();
		Vec3 target = ray.getSecond();
		AABB area = new AABB(origin, target).inflate(16);

		double bestDistance = Double.MAX_VALUE;
		BlockHitResult best = null;
		AbstractContraptionEntity bestEntity = null;
		for (WeakReference<AbstractContraptionEntity> ref : ContraptionHandler.loadedContraptions.get(mc.level).values()) {
			AbstractContraptionEntity entity = ref.get();
			if (entity == null || entity.getContraption() == null || !entity.getBoundingBox().intersects(area))
				continue;
			BlockHitResult hit = ContraptionHandlerClient.rayTraceContraption(origin, target, entity);
			if (hit == null)
				continue;
			double distance = entity.toGlobalVector(hit.getLocation(), 1).distanceTo(origin);
			if (distance < bestDistance) {
				bestDistance = distance;
				best = hit;
				bestEntity = entity;
			}
		}
		if (best == null)
			return;
		StructureBlockInfo info = bestEntity.getContraption().getBlocks().get(best.getBlockPos());
		if (info == null || !DrawerContraptionClicks.isClickableDrawer(info.state(), best.getDirection()))
			return;
		CatnipServices.NETWORK.sendToServer(new ContraptionDrawerClickPacket(bestEntity.getId(), best.getBlockPos(),
			best.getLocation(), best.getDirection(), event.isUseItem()));
		event.setCanceled(true);
		event.setSwingHand(true);
	}
}
