package com.simibubi.create.foundation.mixin.extension;

import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import com.simibubi.create.foundation.platform.AuxiliaryLightManager;

import it.unimi.dsi.fastutil.longs.Long2IntMap;
import net.minecraft.world.level.Level;

/**
 * Attaches the Create-owned extension interface(s) at runtime. Loom's injected interfaces only exist at compile
 * time; without this mixin the game throws NoSuchMethodError outside the dev environment.
 */
@Mixin(Level.class)
public abstract class LevelAttachmentMixin implements com.simibubi.create.foundation.attachment.IAttachmentHolder, AuxiliaryLightManager.Holder {
	/** Read from light engine threads, so volatile; see {@link AuxiliaryLightManager}. */
	@Unique
	@Nullable
	private volatile Long2IntMap create$auxLights;

	@Override
	@Nullable
	public Long2IntMap create$auxLights(boolean create) {
		Long2IntMap lights = create$auxLights;
		if (lights != null || !create)
			return lights;
		synchronized (this) {
			if (create$auxLights == null)
				create$auxLights = AuxiliaryLightManager.createStorage();
			return create$auxLights;
		}
	}
}
