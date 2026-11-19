package com.simibubi.create.compat.extendeddrawers;

import java.util.Map;
import java.util.WeakHashMap;

import org.jetbrains.annotations.Nullable;

import com.simibubi.create.content.contraptions.AbstractContraptionEntity;

import io.github.mattidragon.extendeddrawers.block.CompactingDrawerBlock;
import io.github.mattidragon.extendeddrawers.block.DrawerBlock;
import io.github.mattidragon.extendeddrawers.block.base.StorageDrawerBlock;
import io.github.mattidragon.extendeddrawers.block.entity.CompactingDrawerBlockEntity;
import io.github.mattidragon.extendeddrawers.block.entity.DrawerBlockEntity;
import io.github.mattidragon.extendeddrawers.block.entity.StorageDrawerBlockEntity;
import io.github.mattidragon.extendeddrawers.misc.DrawerRaycastUtil;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.item.PlayerInventoryStorage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageUtil;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.fabric.api.transfer.v1.storage.base.SingleSlotStorage;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

/**
 * [Fabric port] Extended Drawers' own controls on a drawer front while it rides a contraption: right-click puts the held
 * stack into the slot under the crosshair (a quick second right-click puts in every matching stack from the inventory),
 * left-click takes one item (a stack when sneaking). Upgrades, limiters and lock/void toggles stay for placed drawers.
 * <p>
 * Like a vanilla block click, the client sends where on the block it hit ({@link ContraptionDrawerClickPacket}) and
 * the server checks it (that block's front, within reach); re-tracing on the server missed on moving contraptions.
 */
public final class DrawerContraptionClicks {
	/** Extra reach on top of the player's: the contraption keeps moving between the client's click and the server. */
	private static final double REACH_SLACK = 3;
	/** Extended Drawers' default {@code insertAllTime} (its config class needs a library this port doesn't compile against). */
	private static final int INSERT_ALL_TICKS = 10;

	private static final Map<Player, Click> LAST_INSERT = new WeakHashMap<>();

	private DrawerContraptionClicks() {}

	/** Whether clicks on this face of this block are drawer clicks (the front of a normal or compacting drawer). */
	public static boolean isClickableDrawer(BlockState state, Direction face) {
		return (state.getBlock() instanceof DrawerBlock || state.getBlock() instanceof CompactingDrawerBlock)
			&& ((StorageDrawerBlock<?>) state.getBlock()).isFront(state, face);
	}

	static boolean click(ServerPlayer player, AbstractContraptionEntity entity, StructureBlockInfo info, BlockEntity drawer,
						 Vec3 localHit, Direction face, boolean use) {
		Aim aim = aim(player, entity, info, drawer, localHit, face);
		if (aim == null)
			return false;
		return use ? insert(player, entity, info.pos(), drawer, aim) : extract(player, aim);
	}

	private static boolean insert(ServerPlayer player, AbstractContraptionEntity entity, BlockPos localPos, BlockEntity drawer, Aim aim) {
		boolean insertAll = isSecondClick(player, entity, localPos, aim.index);
		ItemStack held = player.getMainHandItem();
		long moved;
		try (Transaction t = Transaction.openOuter()) {
			overrideLock(drawer, aim.index, t); // like Extended Drawers: a click may fill a locked empty slot
			if (insertAll) {
				if (aim.slot.isResourceBlank())
					return false;
				moved = StorageUtil.move(PlayerInventoryStorage.of(player), aim.slot, v -> true, Long.MAX_VALUE, t);
			} else {
				if (held.isEmpty())
					return false;
				moved = aim.slot.insert(ItemVariant.of(held), held.getCount(), t);
			}
			if (moved <= 0)
				return false;
			t.commit();
		}
		if (!insertAll)
			held.shrink((int) Math.min(moved, held.getCount()));
		return true;
	}

	private static boolean extract(ServerPlayer player, Aim aim) {
		if (aim.slot.isResourceBlank())
			return false;
		ItemVariant item = aim.slot.getResource();
		int wanted = player.isShiftKeyDown() ? item.toStack().getMaxStackSize() : 1;
		long taken;
		try (Transaction t = Transaction.openOuter()) {
			taken = aim.slot.extract(item, wanted, t);
			if (taken <= 0)
				return false;
			t.commit();
		}
		player.getInventory().placeItemBackInInventory(item.toStack((int) taken));
		return true;
	}

	private record Aim(int index, SingleSlotStorage<ItemVariant> slot) {}

	private record Click(long time, int entityId, BlockPos pos, int slot) {}

	private static boolean isSecondClick(Player player, AbstractContraptionEntity entity, BlockPos pos, int slot) {
		long time = player.level().getGameTime();
		Click last = LAST_INSERT.remove(player);
		if (last != null && last.entityId == entity.getId() && last.pos.equals(pos) && last.slot == slot
			&& time - last.time < INSERT_ALL_TICKS)
			return true;
		LAST_INSERT.put(player, new Click(time, entity.getId(), pos.immutable(), slot));
		return false;
	}

	private static void overrideLock(BlockEntity drawer, int index, Transaction t) {
		if (drawer instanceof DrawerBlockEntity d)
			d.storages[index].overrideLock(t);
		else if (drawer instanceof CompactingDrawerBlockEntity c)
			c.storage.overrideLock(t);
	}

	/** The slot the client says it clicked, if that is on this drawer's front and within the player's reach. */
	@Nullable
	@SuppressWarnings({"rawtypes", "unchecked"})
	private static Aim aim(Player player, AbstractContraptionEntity entity, StructureBlockInfo info, BlockEntity drawer,
						   Vec3 localHit, Direction face) {
		BlockState state = info.state();
		if (!player.mayBuild() || !isClickableDrawer(state, face))
			return null;
		if (!new AABB(info.pos()).inflate(1e-3).contains(localHit))
			return null;
		double reach = player.blockInteractionRange() + REACH_SLACK;
		if (player.getEyePosition().distanceToSqr(entity.toGlobalVector(localHit, 1)) > reach * reach)
			return null;
		if (drawer instanceof CompactingDrawerBlockEntity c) // detached: one slot, the base item (see DrawerMountedStorage)
			return c.storage.getSlotCount() > 0 ? new Aim(0, c.storage.getSlot(0)) : null;
		if (!(drawer instanceof DrawerBlockEntity))
			return null;
		Vec2 facePos = DrawerRaycastUtil.calculateFaceLocation(info.pos(), localHit, face,
			state.getValue(StorageDrawerBlock.FACING), state.getValue(StorageDrawerBlock.FACE));
		if (facePos == null)
			return null;
		StorageDrawerBlock block = (StorageDrawerBlock) state.getBlock();
		int index = block.getSlotIndex((StorageDrawerBlockEntity) drawer, facePos);
		StorageView<ItemVariant> view = block.getSlot((StorageDrawerBlockEntity) drawer, index);
		return view instanceof SingleSlotStorage<ItemVariant> slot ? new Aim(index, slot) : null;
	}
}
