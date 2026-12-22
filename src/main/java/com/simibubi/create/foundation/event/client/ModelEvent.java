package com.simibubi.create.foundation.event.client;

import java.util.Map;

import com.simibubi.create.foundation.event.bus.Event;

import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;

/**
 * Model loading hooks, for source compatibility with add-ons. Create's own ModelSwapper uses Fabric's ModelLoadingPlugin
 * instead: with ModernFix's dynamic resources the map in {@link ModifyBakingResult} is mostly empty.
 */
public abstract class ModelEvent extends Event {

	public static class ModifyBakingResult extends ModelEvent {
		private final Map<ModelResourceLocation, BakedModel> models;

		public ModifyBakingResult(Map<ModelResourceLocation, BakedModel> models) {
			this.models = models;
		}

		public Map<ModelResourceLocation, BakedModel> getModels() {
			return models;
		}
	}
}
