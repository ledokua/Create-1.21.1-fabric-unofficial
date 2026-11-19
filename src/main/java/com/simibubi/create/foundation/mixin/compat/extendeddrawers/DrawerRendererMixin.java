package com.simibubi.create.foundation.mixin.compat.extendeddrawers;

import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.virtualWorld.VirtualRenderWorld;

import io.github.mattidragon.extendeddrawers.client.renderer.AbstractDrawerBlockEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Position;
import net.minecraft.world.level.Level;

/**
 * [Fabric port] Extended Drawers only draws a drawer's items, counts and icons within a distance of the player,
 * measured from the block entity's position. On a contraption that position is local to the contraption (near 0,0,0),
 * so the fronts were always blank. There the distance is measured from the camera instead: the contraption's render
 * pose is camera-relative, so its translation is the drawer's offset from the camera.
 */
@Mixin(value = AbstractDrawerBlockEntityRenderer.class, remap = false)
public abstract class DrawerRendererMixin {

	@WrapOperation(method = "renderSlot(Lnet/fabricmc/fabric/api/transfer/v1/item/ItemVariant;Ljava/lang/String;ZZLjava/util/List;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;IIILnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/Level;)V",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/core/BlockPos;closerToCenterThan(Lnet/minecraft/core/Position;D)Z", remap = true),
		require = 0)
	private boolean create$drawerSlotOnContraption(BlockPos pos, Position playerPos, double distance, Operation<Boolean> original,
												   @Local(argsOnly = true) Level level, @Local(argsOnly = true) PoseStack poseStack) {
		if (level instanceof VirtualRenderWorld)
			return withinCameraDistance(poseStack, distance);
		return original.call(pos, playerPos, distance);
	}

	@Unique
	private static boolean withinCameraDistance(PoseStack poseStack, double distance) {
		Matrix4f pose = poseStack.last().pose();
		double x = pose.m30(), y = pose.m31(), z = pose.m32();
		return x * x + y * y + z * z < distance * distance;
	}

}
