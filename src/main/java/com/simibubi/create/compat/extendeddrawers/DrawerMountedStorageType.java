package com.simibubi.create.compat.extendeddrawers;

import org.jetbrains.annotations.Nullable;

import com.simibubi.create.api.contraption.storage.item.MountedItemStorageType;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** [Fabric port] Mounted storage type for Extended Drawers; only associated with blocks when the mod is loaded. */
public class DrawerMountedStorageType extends MountedItemStorageType<DrawerMountedStorage> {
	public DrawerMountedStorageType() {
		super(DrawerMountedStorage.CODEC);
	}

	@Override
	@Nullable
	public DrawerMountedStorage mount(Level level, BlockState state, BlockPos pos, @Nullable BlockEntity be) {
		return DrawerMountedStorage.mount(level, state, be);
	}
}
