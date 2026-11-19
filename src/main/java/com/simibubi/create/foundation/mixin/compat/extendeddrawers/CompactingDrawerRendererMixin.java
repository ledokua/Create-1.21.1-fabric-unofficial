package com.simibubi.create.foundation.mixin.compat.extendeddrawers;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.foundation.virtualWorld.VirtualRenderWorld;

import io.github.mattidragon.extendeddrawers.block.entity.CompactingDrawerBlockEntity;
import io.github.mattidragon.extendeddrawers.client.renderer.CompactingDrawerBlockEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Position;

/** [Fabric port] Same as {@link DrawerRendererMixin}, for the compacting drawer's lock/void icons. */
@Mixin(value = CompactingDrawerBlockEntityRenderer.class, remap = false)
public abstract class CompactingDrawerRendererMixin {

	@WrapOperation(method = "renderIcons",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/core/BlockPos;closerToCenterThan(Lnet/minecraft/core/Position;D)Z", remap = true),
		require = 0)
	private boolean create$compactingIconsOnContraption(BlockPos pos, Position playerPos, double distance, Operation<Boolean> original,
														@Local(argsOnly = true) CompactingDrawerBlockEntity drawer) {
		return drawer.getLevel() instanceof VirtualRenderWorld || original.call(pos, playerPos, distance);
	}
}
