package com.simibubi.create.foundation.mixin;

import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;

/** NeoForge's {@code BlockEntity#onLoad} / {@code #onChunkUnloaded} hooks (see BlockEntityExtension). */
@Mixin(LevelChunk.class)
public abstract class LevelChunkBlockEntityHooksMixin {
	@Shadow
	private boolean isInLevel() {
		throw new AssertionError();
	}

	@Inject(method = "addAndRegisterBlockEntity", at = @At("TAIL"))
	private void create$onLoad(BlockEntity blockEntity, CallbackInfo ci) {
		if (isInLevel()) // otherwise the chunk is still loading, see below
			blockEntity.onLoad();
	}

	/** Server: block entities read from disk (or generated) don't go through {@code addAndRegisterBlockEntity}. */
	@Inject(method = "registerAllBlockEntitiesAfterLevelLoad", at = @At("TAIL"))
	private void create$onLoadWithChunk(CallbackInfo ci) {
		List.copyOf(((LevelChunk) (Object) this).getBlockEntities().values()).forEach(BlockEntity::onLoad);
	}

	@Inject(method = "removeBlockEntity", at = @At("HEAD"))
	private void create$removeAuxLight(BlockPos pos, CallbackInfo ci) {
		LevelChunk self = (LevelChunk) (Object) this;
		if (self.getBlockEntity(pos) != null)
			self.getLevel().getAuxLightManager(pos).removeLightAt(pos);
	}

	@Inject(method = "clearAllBlockEntities", at = @At("HEAD"))
	private void create$onChunkUnloaded(CallbackInfo ci) {
		LevelChunk self = (LevelChunk) (Object) this;
		self.getBlockEntities().forEach((pos, blockEntity) -> {
			blockEntity.onChunkUnloaded();
			self.getLevel().getAuxLightManager(pos).forgetLightAt(pos);
		});
	}
}
