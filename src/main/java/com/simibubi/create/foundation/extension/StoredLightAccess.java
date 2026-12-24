package com.simibubi.create.foundation.extension;

import net.minecraft.world.level.block.state.BlockState;

/** Duck on ScalableLux's light engine: a block's light including the one stored for its position (copycats). */
public interface StoredLightAccess {
	int create$withStoredLight(int emission, BlockState state, int x, int y, int z);
}
