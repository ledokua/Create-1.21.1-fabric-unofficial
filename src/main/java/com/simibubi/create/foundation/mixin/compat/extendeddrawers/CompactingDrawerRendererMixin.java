package com.simibubi.create.foundation.mixin.compat.extendeddrawers;

import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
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
														@Local(argsOnly = true) CompactingDrawerBlockEntity drawer, @Local(argsOnly = true) PoseStack poseStack) {
		if (drawer.getLevel() instanceof VirtualRenderWorld) {
			Matrix4f pose = poseStack.last().pose();
			double x = pose.m30(), y = pose.m31(), z = pose.m32();
			return x * x + y * y + z * z < distance * distance;
		}
		return original.call(pos, playerPos, distance);
	}
}
