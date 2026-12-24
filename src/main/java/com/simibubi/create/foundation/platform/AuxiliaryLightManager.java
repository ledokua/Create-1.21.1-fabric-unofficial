package com.simibubi.create.foundation.platform;

import org.jetbrains.annotations.Nullable;

import it.unimi.dsi.fastutil.longs.Long2IntMap;
import it.unimi.dsi.fastutil.longs.Long2IntMaps;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/**
 * NeoForge's auxiliary light storage (lets a block entity report a light level without a block state property, e.g.
 * copycats glowing like their material). Fabric has no equivalent, so this is a per-level in-memory map consulted by
 * {@code BlockLightEmissionMixin} through {@code IBlockExtension#getLightEmission(state, level, pos)}; writers get a
 * light-engine re-check. Values aren't persisted — copycat block entities re-publish theirs in {@code onLoad}.
 * <p>
 * The lights are stored in the level itself ({@link Holder}, by {@code LevelAttachmentMixin}) and only once one is set.
 * They used to be in a static {@code WeakHashMap<Level, AuxiliaryLightManager>}; each value referenced its own key, so
 * no level that ever had a block entity removed could be garbage collected.
 */
public final class AuxiliaryLightManager {

	/** Implemented by every {@link Level}. */
	public interface Holder {
		/** @return this level's lights, or null if none was ever set and {@code create} is false */
		@Nullable
		Long2IntMap create$auxLights(boolean create);
	}

	/** Manager for non-level block getters (virtual worlds): stores nothing. */
	public static final AuxiliaryLightManager NONE = new AuxiliaryLightManager(null);

	/** A short-lived view of the level's lights; don't keep it. */
	public static AuxiliaryLightManager of(Level level) {
		return new AuxiliaryLightManager(level);
	}

	public static Long2IntMap createStorage() {
		return Long2IntMaps.synchronize(new Long2IntOpenHashMap());
	}

	@Nullable
	private final Level level;

	private AuxiliaryLightManager(@Nullable Level level) {
		this.level = level;
	}

	@Nullable
	private Long2IntMap lights(boolean create) {
		return level == null ? null : ((Holder) level).create$auxLights(create);
	}

	public void setLightAt(BlockPos pos, int value) {
		Long2IntMap lights = lights(value > 0);
		if (lights == null)
			return;
		long key = pos.asLong();
		int previous = value > 0 ? lights.put(key, value) : lights.remove(key);
		if (previous != value)
			level.getChunkSource().getLightEngine().checkBlock(pos);
	}

	public void removeLightAt(BlockPos pos) {
		setLightAt(pos, 0);
	}

	/**
	 * The chunk is unloading: drop the value without a light check. A check would put the light out in neighbouring chunks
	 * that aren't saved yet; vanilla light sources don't do that either.
	 */
	public void forgetLightAt(BlockPos pos) {
		Long2IntMap lights = lights(false);
		if (lights != null)
			lights.remove(pos.asLong());
	}

	public int getLightAt(BlockPos pos) {
		return getLightAt(pos.asLong());
	}

	public int getLightAt(long pos) {
		Long2IntMap lights = lights(false);
		return lights == null ? 0 : lights.get(pos);
	}
}
