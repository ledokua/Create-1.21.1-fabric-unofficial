package com.simibubi.create.foundation.render;

import com.simibubi.create.foundation.virtualWorld.VirtualRenderWorld;

import dev.engine_room.flywheel.lib.visualization.VisualizationHelper;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * [Fabric port] Client only: use this instead of {@link VisualizationHelper#queueUpdate(BlockEntity)} for block entities
 * that can be part of a contraption.
 */
public class VisualUpdateHelper {
	/**
	 * Queues an update of the block entity's visual, unless it lives in a contraption's {@link VirtualRenderWorld}.
	 *
	 * <p>The visuals in there are created and updated by the contraption's own visual, never by a visualization manager
	 * of the render world. Queueing an update would only make Flywheel create a manager for it that is never run or
	 * removed, and which keeps the render world, its block entities and the client level behind it in memory.
	 */
	public static void queueUpdate(BlockEntity blockEntity) {
		if (blockEntity.getLevel() instanceof VirtualRenderWorld)
			return;
		VisualizationHelper.queueUpdate(blockEntity);
	}
}
