package com.simibubi.create.compat.tomsstorage;

import java.util.HashMap;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.foundation.transfer.item.IItemHandler;
import com.simibubi.create.foundation.transfer.item.ItemHandlerHelper;
import com.tom.storagemod.Content;
import com.tom.storagemod.block.entity.StorageTerminalBlockEntity;
import com.tom.storagemod.inventory.StoredItemStack;
import com.tom.storagemod.inventory.TerminalItemStack;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * [Fabric port] A Tom's Simple Storage terminal that isn't in the world: it lists and moves the items of every storage
 * mounted on one contraption (drawers, chests, vaults, ...) through Tom's own terminal menu. Opened by clicking a
 * storage terminal or an Extended Drawers access point on a moving contraption ({@link TerminalInteraction}).
 * <p>
 * Tom's menu only uses the terminal's item list, pull/push/drop, its reach check and its sort/search settings, which
 * this class overrides; the world-bound parts of the real terminal (network cache, ticking, beacon range) are unused.
 */
public class ContraptionTerminal extends StorageTerminalBlockEntity {
	private static final int REFRESH_TICKS = 10;
	private static final double REACH = 8;

	private final AbstractContraptionEntity entity;
	private final BlockPos localPos;
	@Nullable
	private final CompoundTag settings; // the terminal block's own data on the contraption, so settings move back with it
	private Map<StoredItemStack, TerminalItemStack> items = new HashMap<>();
	private long fingerprint;
	private int changeCount;
	private int slotCount;
	private int freeCount;
	private long nextRefresh;
	private boolean refreshNow = true;

	public ContraptionTerminal(AbstractContraptionEntity entity, BlockPos localPos, @Nullable CompoundTag settings) {
		super(BlockPos.ZERO, Content.terminal.get().defaultBlockState());
		this.entity = entity;
		this.localPos = localPos;
		this.settings = settings;
		if (settings != null)
			loadAdditional(settings, entity.level().registryAccess());
	}

	private IItemHandler inventory() {
		return entity.getContraption().getStorage().getAllItems();
	}

	@Override
	public AbstractContainerMenu createMenu(int id, Inventory plInv, Player player) {
		refreshNow = true;
		return super.createMenu(id, plInv, player);
	}

	@Override
	public Component getDisplayName() {
		return entity.getContraption().getBlocks().get(localPos).state().getBlock().getName();
	}

	@Override
	public Map<StoredItemStack, TerminalItemStack> getStacks() {
		long time = entity.level().getGameTime();
		if (refreshNow || time >= nextRefresh) {
			refresh();
			refreshNow = false;
			nextRefresh = time + REFRESH_TICKS;
		}
		return items;
	}

	private void refresh() {
		IItemHandler inv = inventory();
		Map<StoredItemStack, TerminalItemStack> map = new HashMap<>();
		long print = inv.getSlots();
		int free = 0;
		for (int i = 0; i < inv.getSlots(); i++) {
			ItemStack stack = inv.getStackInSlot(i);
			if (stack.isEmpty()) {
				free++;
				continue;
			}
			TerminalItemStack entry = new TerminalItemStack(new StoredItemStack(stack.copyWithCount(1), stack.getCount()));
			map.merge(entry, entry, TerminalItemStack::merge);
			print = print * 31 + ItemStack.hashItemAndComponents(stack) * 17L + stack.getCount();
		}
		map.replaceAll((k, v) -> new TerminalItemStack(v));
		items = map;
		slotCount = Math.min(inv.getSlots(), Short.MAX_VALUE);
		freeCount = Math.min(free, Short.MAX_VALUE);
		if (print != fingerprint) {
			fingerprint = print;
			changeCount++;
		}
	}

	@Override
	public StoredItemStack pullStack(StoredItemStack stack, long max) {
		if (stack == null || max <= 0)
			return null;
		refreshNow = true;
		IItemHandler inv = inventory();
		ItemStack wanted = stack.getStack();
		ItemStack pulled = ItemStack.EMPTY;
		long left = Math.min(max, wanted.getMaxStackSize());
		for (int i = 0; i < inv.getSlots() && left > 0; i++) {
			if (!ItemStack.isSameItemSameComponents(inv.getStackInSlot(i), wanted))
				continue;
			ItemStack got = inv.extractItem(i, (int) left, false);
			if (got.isEmpty())
				continue;
			if (pulled.isEmpty())
				pulled = got;
			else
				pulled.grow(got.getCount());
			left -= got.getCount();
		}
		return pulled.isEmpty() ? null : new StoredItemStack(pulled);
	}

	@Override
	public StoredItemStack pushStack(StoredItemStack stack) {
		if (stack == null)
			return null;
		refreshNow = true;
		ItemStack rest = ItemHandlerHelper.insertItemStacked(inventory(), stack.getActualStack(), false);
		return rest.isEmpty() ? null : new StoredItemStack(rest);
	}

	@Override
	public void dropItem(ItemStack stack) {
		Vec3 pos = globalCenter();
		Containers.dropItemStack(entity.level(), pos.x, pos.y, pos.z, stack);
	}

	private Vec3 globalCenter() {
		return entity.toGlobalVector(Vec3.atCenterOf(localPos), 1);
	}

	@Override
	public boolean canInteractWith(Player player, boolean menuCheck) {
		return entity.isAlive() && player.level() == entity.level() && player.distanceToSqr(globalCenter()) < REACH * REACH;
	}

	@Override
	public void updateServer() {
		// not in the world, never ticked
	}

	@Override
	public void setSorting(int newC) {
		super.setSorting(newC);
		saveSettings();
	}

	@Override
	public void setModes(int modes) {
		super.setModes(modes);
		saveSettings();
	}

	@Override
	public void setSearchType(int searchType) {
		super.setSearchType(searchType);
		saveSettings();
	}

	private void saveSettings() {
		if (settings == null)
			return;
		settings.putInt("sorting", getSorting());
		settings.putInt("modes", getModes());
		settings.putInt("searchType", getSearchType());
	}

	@Override
	public int getChangeCount() {
		return changeCount;
	}

	@Override
	public int getSlotCount() {
		return slotCount;
	}

	@Override
	public int getFreeCount() {
		return freeCount;
	}

	@Override
	public int getBeaconLevel() {
		return -1;
	}
}
