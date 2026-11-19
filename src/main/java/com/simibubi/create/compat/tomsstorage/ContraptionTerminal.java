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
 * <p>
 * Every storage access first checks the contraption is still assembled: on disassembly the mounted storages are copied
 * into the placed blocks but keep their own copy, and Tom's menu packets can arrive before the menu's validity check
 * closes it, so pulling from them then would duplicate items (and pushing would lose them).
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
	private long lastRefresh = Long.MIN_VALUE;
	private boolean refreshNow = true;

	public ContraptionTerminal(AbstractContraptionEntity entity, BlockPos localPos, @Nullable CompoundTag settings) {
		super(BlockPos.ZERO, Content.terminal.get().defaultBlockState());
		this.entity = entity;
		this.localPos = localPos;
		this.settings = settings;
		if (settings != null)
			loadAdditional(settings, entity.level().registryAccess());
	}

	/** The contraption is still moving and its mounted storages are the real ones (not left over after disassembly). */
	private boolean live() {
		var contraption = entity.getContraption();
		return entity.isAlive() && contraption != null && !contraption.disassembled && contraption.getStorage().isInitialized();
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
		if (!live()) {
			if (!items.isEmpty()) {
				items = new HashMap<>();
				slotCount = freeCount = 0;
				changeCount++;
			}
			return items;
		}
		long time = entity.level().getGameTime();
		// a forced refresh (after this terminal moved items) at most once per tick: a space-click pushes up to 27 stacks
		if ((refreshNow && time != lastRefresh) || time >= nextRefresh) {
			refresh(refreshNow);
			refreshNow = false;
			lastRefresh = time;
			nextRefresh = time + REFRESH_TICKS;
		}
		return items;
	}

	private void refresh(boolean force) {
		IItemHandler inv = inventory();
		int slots = inv.getSlots();
		// pass 1: fingerprint only (no allocations for storages that hand out their own stacks); stop if nothing changed
		long print = slots;
		int free = 0;
		for (int i = 0; i < slots; i++) {
			ItemStack stack = inv.getStackInSlot(i);
			if (stack.isEmpty()) {
				free++;
				continue;
			}
			print = print * 31 + i;
			print = print * 1_000_003L + ItemStack.hashItemAndComponents(stack);
			print = print * 31 + stack.getCount();
		}
		slotCount = Math.min(slots, Short.MAX_VALUE);
		freeCount = Math.min(free, Short.MAX_VALUE);
		if (print == fingerprint && !force)
			return;
		// pass 2: rebuild the list
		Map<StoredItemStack, TerminalItemStack> map = new HashMap<>();
		for (int i = 0; i < slots; i++) {
			ItemStack stack = inv.getStackInSlot(i);
			if (stack.isEmpty())
				continue;
			TerminalItemStack entry = new TerminalItemStack(new StoredItemStack(stack.copyWithCount(1), stack.getCount()));
			map.merge(entry, entry, TerminalItemStack::merge);
		}
		map.replaceAll((k, v) -> new TerminalItemStack(v));
		items = map;
		if (print != fingerprint) {
			fingerprint = print;
			changeCount++;
		}
	}

	@Override
	public StoredItemStack pullStack(StoredItemStack stack, long max) {
		if (stack == null || max <= 0 || !live())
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
		if (!live())
			return new StoredItemStack(stack.getActualStack()); // nothing taken: the caller keeps or drops it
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
		return live() && player.level() == entity.level() && player.distanceToSqr(globalCenter()) < REACH * REACH;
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
