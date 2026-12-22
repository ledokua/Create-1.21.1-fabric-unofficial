package com.simibubi.create.foundation.model;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import org.jetbrains.annotations.Nullable;

import com.simibubi.create.Create;
import com.simibubi.create.foundation.block.render.CustomBlockModels;
import com.simibubi.create.foundation.item.render.CustomItemModels;
import com.simibubi.create.foundation.item.render.CustomRenderedItemModel;
import com.simibubi.create.foundation.item.render.CustomRenderedItems;

import net.createmod.catnip.registry.RegisteredObjectsHelper;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelModifier;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

import com.simibubi.create.foundation.event.bus.IEventBus;

public class ModelSwapper {

	protected CustomBlockModels customBlockModels = new CustomBlockModels();
	protected CustomItemModels customItemModels = new CustomItemModels();

	public CustomBlockModels getCustomBlockModels() {
		return customBlockModels;
	}

	public CustomItemModels getCustomItemModels() {
		return customItemModels;
	}

	/** After every other mod's wrapper: Create's models have always been the outermost ones. */
	private static final ResourceLocation WRAP_PHASE = Create.asResource("model_swapper");

	private record Swaps(Map<ResourceLocation, Function<BakedModel, BakedModel>> blocks, Map<ResourceLocation, Function<BakedModel, BakedModel>> items) {}

	@Nullable
	private volatile Swaps swaps;

	/**
	 * [Fabric port] Upstream replaces the models in the finished map (NeoForge's ModifyBakingResult). With ModernFix's
	 * {@code mixin.perf.dynamic_resources} that map is still empty then, as models are baked when first used, so the
	 * wrappers were built around null and crashed when drawn. Wrapping each top-level model right after it is baked
	 * works for both.
	 */
	public void registerListeners(IEventBus modEventBus) {
		ModelLoadingPlugin.register(context -> {
			context.modifyModelAfterBake().addPhaseOrdering(ModelModifier.WRAP_LAST_PHASE, WRAP_PHASE);
			context.modifyModelAfterBake().register(WRAP_PHASE, (model, bakeContext) -> swap(bakeContext.topLevelId(), model));
		});
	}

	/** @param id null for models that aren't a block state's or an item's own (sub-models, partial models) */
	@Nullable
	private BakedModel swap(@Nullable ModelResourceLocation id, @Nullable BakedModel model) {
		if (id == null || model == null)
			return model;
		Swaps swaps = swaps();
		Function<BakedModel, BakedModel> func = (id.getVariant().equals(ModelResourceLocation.INVENTORY_VARIANT) ? swaps.items : swaps.blocks).get(id.id());
		return func == null ? model : func.apply(model);
	}

	/** Collected at the first bake, when all blocks and items are registered. Bakes may come from several threads. */
	private Swaps swaps() {
		Swaps result = swaps;
		if (result != null)
			return result;
		synchronized (this) {
			if (swaps == null) {
				Map<ResourceLocation, Function<BakedModel, BakedModel>> blocks = new HashMap<>();
				Map<ResourceLocation, Function<BakedModel, BakedModel>> items = new HashMap<>();
				customBlockModels.forEach((block, func) -> blocks.put(RegisteredObjectsHelper.getKeyOrThrow(block), func::apply));
				customItemModels.forEach((item, func) -> items.put(RegisteredObjectsHelper.getKeyOrThrow(item), func::apply));
				CustomRenderedItems.forEach(item -> items.merge(RegisteredObjectsHelper.getKeyOrThrow(item), CustomRenderedItemModel::new, Function::andThen));
				swaps = new Swaps(blocks, items);
			}
			return swaps;
		}
	}

	public static <T extends BakedModel> void swapModels(Map<ModelResourceLocation, BakedModel> modelRegistry,
		List<ModelResourceLocation> locations, Function<BakedModel, T> factory) {
		locations.forEach(location -> {
			swapModels(modelRegistry, location, factory);
		});
	}

	public static <T extends BakedModel> void swapModels(Map<ModelResourceLocation, BakedModel> modelRegistry,
		ModelResourceLocation location, Function<BakedModel, T> factory) {
		BakedModel model = modelRegistry.get(location);
		if (model != null) // not baked (yet), see registerListeners
			modelRegistry.put(location, factory.apply(model));
	}

	public static List<ModelResourceLocation> getAllBlockStateModelLocations(Block block) {
		List<ModelResourceLocation> models = new ArrayList<>();
		ResourceLocation blockRl = RegisteredObjectsHelper.getKeyOrThrow(block);
		block.getStateDefinition()
			.getPossibleStates()
			.forEach(state -> {
				models.add(BlockModelShaper.stateToModelLocation(blockRl, state));
			});
		return models;
	}

	public static ModelResourceLocation getItemModelLocation(Item item) {
		return new ModelResourceLocation(RegisteredObjectsHelper.getKeyOrThrow(item), "inventory");
	}

}
