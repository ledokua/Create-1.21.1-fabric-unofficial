package com.simibubi.create.foundation.mixin.compat.scalablelux;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.foundation.extension.StoredLightAccess;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * [Fabric port] ScalableLux replaces vanilla's light engine and only asks the block state for its light, so the hook in
 * {@code BlockLightEmissionMixin} never runs and glowing copycats stay dark. Adds the light stored for the position. Here:
 * another light went out nearby, and what glows by itself must keep its own light.
 */
@Pseudo
@Mixin(targets = "ca.spottedleaf.starlight.common.light.StarLightEngine", remap = false)
public abstract class StarLightEngineMixin implements StoredLightAccess {
	@Shadow
	@Final
	protected Level world;

	@Shadow
	@Final
	protected boolean skylightPropagator;

	@Override
	public int create$withStoredLight(int emission, BlockState state, int x, int y, int z) {
		// cheap checks first: this runs for every block the light passes, on several threads
		if (skylightPropagator || world == null || !state.hasBlockEntity())
			return emission;
		return Math.max(emission, world.getAuxLightManager(BlockPos.ZERO).getLightAt(BlockPos.asLong(x, y, z)));
	}

	@WrapOperation(method = "performLightDecrease", require = 0,
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;getLightEmission()I", remap = true))
	private int create$storedLight(BlockState state, Operation<Integer> original, @Local(name = "offX") int x, @Local(name = "offY") int y,
		@Local(name = "offZ") int z) {
		return create$withStoredLight(original.call(state), state, x, y, z);
	}
}
