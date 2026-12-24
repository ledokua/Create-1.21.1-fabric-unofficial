package com.simibubi.create.foundation.mixin.compat.scalablelux;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.foundation.extension.StoredLightAccess;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LightChunkGetter;

/** [Fabric port] See {@link StarLightEngineMixin}. Here: a block's light is checked, or compared with a neighbouring chunk. */
@Pseudo
@Mixin(targets = "ca.spottedleaf.starlight.common.light.BlockStarLightEngine", remap = false)
public abstract class BlockStarLightEngineMixin {
	@WrapOperation(method = "checkBlock", require = 0,
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;getLightEmission()I", remap = true))
	private int create$checkStoredLight(BlockState state, Operation<Integer> original, LightChunkGetter lightAccess, int x, int y, int z) {
		return ((StoredLightAccess) this).create$withStoredLight(original.call(state), state, x, y, z);
	}

	@WrapOperation(method = "calculateLightValue", require = 0,
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;getLightEmission()I", remap = true))
	private int create$calculateStoredLight(BlockState state, Operation<Integer> original, LightChunkGetter lightAccess, int x, int y, int z, int expect) {
		return ((StoredLightAccess) this).create$withStoredLight(original.call(state), state, x, y, z);
	}
}
