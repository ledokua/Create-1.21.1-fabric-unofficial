package com.simibubi.create.compat.extendeddrawers;

import org.jetbrains.annotations.Nullable;

import com.simibubi.create.AllMountedStorageTypes;
import com.simibubi.create.api.contraption.storage.item.MountedItemStorageType;
import com.simibubi.create.api.registry.SimpleRegistry;
import com.simibubi.create.foundation.transfer.capability.bridge.StorageItemHandler;
import com.simibubi.create.foundation.transfer.item.IItemHandlerModifiable;

import io.github.mattidragon.extendeddrawers.block.CompactingDrawerBlock;
import io.github.mattidragon.extendeddrawers.block.DrawerBlock;
import io.github.mattidragon.extendeddrawers.block.entity.CompactingDrawerBlockEntity;
import io.github.mattidragon.extendeddrawers.block.entity.DrawerBlockEntity;
import io.github.mattidragon.extendeddrawers.block.entity.StorageDrawerBlockEntity;
import io.github.mattidragon.extendeddrawers.storage.DrawerStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * [Fabric port] Extended Drawers on contraptions. Every reference to Extended Drawers classes lives here and is only
 * reached when the mod is installed.
 */
public final class ExtendedDrawersCompat {
	private static boolean loaded;

	private ExtendedDrawersCompat() {}

	public static void init() {
		loaded = true;
		MountedItemStorageType.REGISTRY.registerProvider(new SimpleRegistry.Provider<>() {
			@Override
			@Nullable
			public MountedItemStorageType<?> get(Block block) {
				// shadow drawers mirror a drawer network and hold nothing themselves: they stay plain moved blocks
				return block instanceof DrawerBlock || block instanceof CompactingDrawerBlock
					? AllMountedStorageTypes.EXTENDED_DRAWER.get()
					: null;
			}
		});
	}

	static boolean isStorageDrawer(BlockEntity be) {
		return loaded && (be instanceof DrawerBlockEntity || be instanceof CompactingDrawerBlockEntity);
	}

	@Nullable
	static IItemHandlerModifiable handlerOf(BlockEntity be) {
		if (!loaded)
			return null;
		if (be instanceof DrawerBlockEntity drawer)
			return (IItemHandlerModifiable) StorageItemHandler.of(drawer.combinedStorage);
		if (be instanceof CompactingDrawerBlockEntity drawer)
			return (IItemHandlerModifiable) StorageItemHandler.of(drawer.storage);
		return null;
	}

	/** Lets the placed drawer resort its slots, refresh its network and send its new contents to clients. */
	static void afterUnmount(BlockEntity be) {
		if (loaded && be instanceof StorageDrawerBlockEntity drawer)
			drawer.onSlotChanged(true);
	}

	/**
	 * Inserts ({@code count > 0}) into or extracts ({@code count < 0}) from one drawer slot without a transaction, by
	 * rewriting the slot's saved data with the drawer's own rules (capacity, lock, voiding, duping).
	 * <p>
	 * Needed when a Fabric transfer (e.g. a hopper under a portable storage interface) commits: Create's bridge then
	 * applies the change from the transaction's outer close callback, where Fabric forbids opening the transaction a
	 * drawer slot needs.
	 *
	 * @return how many items were taken (insert) or given (extract)
	 */
	static long applyWithoutTransaction(BlockEntity be, int slot, ItemStack stack, long count, HolderLookup.Provider registries) {
		DrawerStorage target = null;
		if (be instanceof DrawerBlockEntity drawer && slot >= 0 && slot < drawer.combinedStorage.getSlotCount()
			&& drawer.combinedStorage.getSlot(slot) instanceof DrawerStorage drawerSlot)
			target = drawerSlot;
		else if (be instanceof CompactingDrawerBlockEntity drawer && slot == 0 && drawer.storage.getSlotCount() == 1)
			target = drawer.storage; // detached: no compression ladder, one slot holding the base item
		if (target == null || count == 0)
			return 0;

		var ops = registries.createSerializationContext(NbtOps.INSTANCE);
		CompoundTag tag = new CompoundTag();
		target.writeNbt(tag, registries);
		ItemVariant item = ItemVariant.CODEC.parse(ops, tag.getCompound("item")).result().orElse(ItemVariant.blank());
		long amount = tag.getLong("amount");
		ItemVariant resource = ItemVariant.of(stack);
		long moved;

		if (count > 0) {
			if (!item.isBlank() && !item.equals(resource))
				return 0;
			if (item.isBlank()) {
				if (target.isLocked())
					return 0;
				item = resource;
				tag.put("item", ItemVariant.CODEC.encodeStart(ops, item).getOrThrow());
				tag.putLong("amount", 0);
				target.readNbt(tag, registries); // capacity depends on the item
			}
			long stored = Math.min(count, Math.max(0, target.getCapacity() - amount));
			amount += stored;
			moved = target.isVoiding() ? count : stored;
		} else {
			if (item.isBlank() || !item.equals(resource))
				return 0;
			long wanted = -count;
			moved = target.isDuping() ? wanted : Math.min(wanted, amount);
			if (!target.isDuping())
				amount -= moved;
			if (amount == 0 && !target.isLocked() && !target.isDuping())
				item = ItemVariant.blank();
		}

		tag.put("item", ItemVariant.CODEC.encodeStart(ops, item).getOrThrow());
		tag.putLong("amount", amount);
		target.readNbt(tag, registries);
		if (be instanceof StorageDrawerBlockEntity drawer)
			drawer.onSlotChanged(true); // detached (no level): only re-sorts the slots
		return moved;
	}

	static boolean click(net.minecraft.server.level.ServerPlayer player, com.simibubi.create.content.contraptions.AbstractContraptionEntity entity,
						 net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo info, BlockEntity drawer,
						 net.minecraft.world.phys.Vec3 localHit, net.minecraft.core.Direction face, boolean use) {
		return loaded && DrawerContraptionClicks.click(player, entity, info, drawer, localHit, face, use);
	}

	/** Whether this drawer slot already holds a different item (so an insert of {@code stack} must fail), without allocating. */
	static boolean holdsOtherItem(IItemHandlerModifiable handler, int slot, ItemStack stack) {
		if (!(handler instanceof StorageItemHandler bridge)
			|| !(bridge.storage() instanceof net.fabricmc.fabric.api.transfer.v1.storage.SlottedStorage<ItemVariant> slotted)
			|| slot < 0 || slot >= slotted.getSlotCount())
			return false;
		var view = slotted.getSlot(slot);
		return !view.isResourceBlank() && !view.getResource().matches(stack);
	}
}
