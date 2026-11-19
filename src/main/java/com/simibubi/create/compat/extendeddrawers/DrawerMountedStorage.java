package com.simibubi.create.compat.extendeddrawers;

import org.jetbrains.annotations.Nullable;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.simibubi.create.AllMountedStorageTypes;
import com.simibubi.create.api.contraption.storage.SyncedMountedStorage;
import com.simibubi.create.api.contraption.storage.item.MountedItemStorage;
import com.simibubi.create.content.contraptions.Contraption;
import com.simibubi.create.foundation.platform.ServerLifecycleHooks;
import com.simibubi.create.foundation.transfer.item.IItemHandlerModifiable;
import com.simibubi.create.foundation.transfer.item.wrapper.EmptyItemHandler;

import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;

/**
 * [Fabric port] An Extended Drawers drawer (normal or compacting) mounted on a contraption.
 * <p>
 * Holds a detached copy of the drawer's block entity (no level, so it never touches the world or the drawer network)
 * and exposes its own Fabric storage, so every drawer rule (capacity, upgrades, limiters, locks, voiding, compacting)
 * applies unchanged. Contents go back into the placed drawer on disassembly and are synced to the client so the
 * drawer front shows the current counts while moving.
 * <p>
 * Only {@link ExtendedDrawersCompat} touches Extended Drawers classes; this class loads without the mod.
 */
public class DrawerMountedStorage extends MountedItemStorage implements SyncedMountedStorage {
	public static final MapCodec<DrawerMountedStorage> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
		BlockState.CODEC.fieldOf("state").forGetter(s -> s.state),
		CompoundTag.CODEC.fieldOf("data").forGetter(DrawerMountedStorage::data)
	).apply(i, DrawerMountedStorage::new));

	private final BlockState state;
	// replaced, never mutated: sync packets are encoded off the server thread (Netty) and read it there
	private volatile CompoundTag data;

	// server side, created on first use
	@Nullable
	private BlockEntity drawer;
	@Nullable
	private HolderLookup.Provider registries;
	@Nullable
	private IItemHandlerModifiable handler;
	private boolean dirty;

	public DrawerMountedStorage(BlockState state, CompoundTag data) {
		super(AllMountedStorageTypes.EXTENDED_DRAWER.get());
		this.state = state;
		this.data = data;
	}

	@Nullable
	public static DrawerMountedStorage mount(Level level, BlockState state, @Nullable BlockEntity be) {
		if (be == null || !ExtendedDrawersCompat.isStorageDrawer(be))
			return null;
		return new DrawerMountedStorage(state, be.saveCustomOnly(level.registryAccess()));
	}

	/**
	 * The drawer's saved data. On the server thread (contraption saves, unmount, spawn packets) it is re-taken from the
	 * live drawer; elsewhere (sync packets encoded on Netty threads) it is the snapshot taken in {@link #markClean()},
	 * so the live drawer is never read while the server thread changes it.
	 */
	public CompoundTag data() {
		if (drawer != null && registries != null && onServerThread())
			data = drawer.saveCustomOnly(registries);
		return data;
	}

	private static boolean onServerThread() {
		MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
		return server != null && server.isSameThread();
	}

	private IItemHandlerModifiable handler() {
		if (handler != null)
			return handler;
		MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
		if (server == null || !(state.getBlock() instanceof EntityBlock entityBlock))
			return (IItemHandlerModifiable) EmptyItemHandler.INSTANCE; // client copy: only used for afterSync
		BlockEntity be = entityBlock.newBlockEntity(BlockPos.ZERO, state);
		IItemHandlerModifiable storage = be == null ? null : ExtendedDrawersCompat.handlerOf(be);
		if (storage == null)
			return (IItemHandlerModifiable) EmptyItemHandler.INSTANCE;
		registries = server.registryAccess();
		be.loadCustomOnly(data, registries);
		drawer = be;
		handler = storage;
		return handler;
	}

	@Override
	public void unmount(Level level, BlockState state, BlockPos pos, @Nullable BlockEntity be) {
		if (be == null || !ExtendedDrawersCompat.isStorageDrawer(be))
			return;
		be.loadCustomOnly(data(), level.registryAccess());
		be.setChanged();
		ExtendedDrawersCompat.afterUnmount(be);
	}

	@Override
	public boolean handleInteraction(ServerPlayer player, Contraption contraption, StructureBlockInfo info) {
		return false; // no inventory screen; clicks on the front come as ContraptionDrawerClickPacket
	}

	/** A right- or left-click on the drawer front while it moves ({@link ContraptionDrawerClickPacket}). */
	public boolean handleClick(ServerPlayer player, com.simibubi.create.content.contraptions.AbstractContraptionEntity entity,
							   StructureBlockInfo info, net.minecraft.world.phys.Vec3 localHit, net.minecraft.core.Direction face, boolean use) {
		handler();
		if (drawer == null)
			return false;
		boolean done = ExtendedDrawersCompat.click(player, entity, info, drawer, localHit, face, use);
		if (done)
			dirty = true;
		return done;
	}

	// SyncedMountedStorage: keeps the drawer front on the moving contraption current

	@Override
	public boolean isDirty() {
		return dirty;
	}

	/** Called on the server thread right before the sync packet is built: snapshot the data that packet will carry. */
	@Override
	public void markClean() {
		dirty = false;
		data();
	}

	@Override
	public void afterSync(Contraption contraption, BlockPos localPos) {
		BlockEntity be = contraption.getBlockEntityClientSide(localPos);
		if (be != null)
			initClientBlockEntity(be, contraption.entity.level().registryAccess());
	}

	/**
	 * The client builds the contraption's render block entities from the block data captured at assembly; a player
	 * who starts tracking the contraption later would see those old counts until the next change. Load the synced data.
	 */
	@Override
	public void initClientBlockEntity(BlockEntity be, HolderLookup.Provider registries) {
		if (ExtendedDrawersCompat.isStorageDrawer(be))
			be.loadCustomOnly(data, registries);
	}

	// IItemHandlerModifiable, delegating to the drawer's own storage

	@Override
	public int getSlots() {
		return handler().getSlots();
	}

	@Override
	public ItemStack getStackInSlot(int slot) {
		return handler().getStackInSlot(slot);
	}

	@Override
	public void setStackInSlot(int slot, ItemStack stack) {
		handler().setStackInSlot(slot, stack);
		dirty = true;
	}

	/**
	 * False inside a Fabric transaction's close callbacks, where Create's bridge applies committed changes and no
	 * transaction may be opened; the drawer slot is changed directly then.
	 */
	private static boolean transactionsAllowed() {
		Transaction.Lifecycle lifecycle = Transaction.getLifecycle();
		return lifecycle == Transaction.Lifecycle.NONE || lifecycle == Transaction.Lifecycle.OPEN;
	}

	@Override
	public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
		if (!simulate && !stack.isEmpty() && !transactionsAllowed()) {
			handler();
			if (drawer == null || registries == null)
				return stack;
			long taken = ExtendedDrawersCompat.applyWithoutTransaction(drawer, slot, stack, stack.getCount(), registries);
			if (taken > 0)
				dirty = true;
			return taken >= stack.getCount() ? ItemStack.EMPTY : stack.copyWithCount(stack.getCount() - (int) taken);
		}
		if (!stack.isEmpty() && ExtendedDrawersCompat.holdsOtherItem(handler(), slot, stack))
			return stack; // cheap reject before the bridge opens a transaction: Create's first-fit scans try every slot
		ItemStack remainder = handler().insertItem(slot, stack, simulate);
		if (!simulate && remainder.getCount() != stack.getCount())
			dirty = true;
		return remainder;
	}

	@Override
	public ItemStack extractItem(int slot, int amount, boolean simulate) {
		if (!simulate && amount > 0 && !transactionsAllowed()) {
			ItemStack inSlot = handler().getStackInSlot(slot);
			if (drawer == null || registries == null || inSlot.isEmpty())
				return ItemStack.EMPTY;
			long given = ExtendedDrawersCompat.applyWithoutTransaction(drawer, slot, inSlot, -amount, registries);
			if (given <= 0)
				return ItemStack.EMPTY;
			dirty = true;
			return inSlot.copyWithCount((int) given);
		}
		ItemStack extracted = handler().extractItem(slot, amount, simulate);
		if (!simulate && !extracted.isEmpty())
			dirty = true;
		return extracted;
	}

	@Override
	public int getSlotLimit(int slot) {
		return handler().getSlotLimit(slot);
	}

	@Override
	public boolean isItemValid(int slot, ItemStack stack) {
		return handler().isItemValid(slot, stack);
	}
}
