package com.simibubi.create.foundation.mixin;

import java.util.ArrayList;
import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;

/** NeoForge's {@code BlockEntity#onLoad} / {@code #onChunkUnloaded} hooks (see BlockEntityExtension). */
@Mixin(LevelChunk.class)
public class LevelChunkBlockEntityHooksMixin {
	@Inject(method = "addAndRegisterBlockEntity", at = @At("TAIL"))
	private void create$onLoad(BlockEntity blockEntity, CallbackInfo ci) {
		blockEntity.onLoad();
	}

	/**
	 * Server: block entities read from disk (or generated) don't go through {@code addAndRegisterBlockEntity}.
	 * <p>
	 * Only on the next tick, as on NeoForge: the chunk isn't available yet, so a block entity asking the level for a block
	 * in it would make the server thread wait for itself forever. And only for Create's kind of block entity: other mods
	 * have methods of their own that happen to be called {@code onLoad} (Tom's Storage does, and asks for blocks there).
	 */
	@Inject(method = "registerAllBlockEntitiesAfterLevelLoad", at = @At("TAIL"))
	private void create$onLoadWithChunk(CallbackInfo ci) {
		LevelChunk self = (LevelChunk) (Object) this;
		if (!(self.getLevel() instanceof ServerLevel level))
			return;
		List<BlockEntity> loaded = null;
		for (BlockEntity blockEntity : self.getBlockEntities().values())
			if (blockEntity instanceof SmartBlockEntity) {
				if (loaded == null)
					loaded = new ArrayList<>();
				loaded.add(blockEntity);
			}
		if (loaded == null)
			return;
		List<BlockEntity> toLoad = loaded;
		MinecraftServer server = level.getServer();
		server.tell(new TickTask(server.getTickCount(), () -> toLoad.forEach(blockEntity -> {
			if (!blockEntity.isRemoved())
				blockEntity.onLoad();
		})));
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
