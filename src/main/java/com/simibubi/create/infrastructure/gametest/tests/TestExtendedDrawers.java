package com.simibubi.create.infrastructure.gametest.tests;

import com.simibubi.create.api.contraption.storage.item.MountedItemStorage;
import com.simibubi.create.api.contraption.storage.item.MountedItemStorageType;
import com.simibubi.create.compat.Mods;
import com.simibubi.create.compat.extendeddrawers.DrawerMountedStorage;
import com.simibubi.create.foundation.transfer.item.IItemHandler;
import com.simibubi.create.infrastructure.gametest.CreateGameTestHelper;
import com.simibubi.create.infrastructure.gametest.GameTestGroup;

import it.unimi.dsi.fastutil.objects.Object2LongMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * [Fabric port] Extended Drawers as contraption storage (compat/extendeddrawers). Needs the mod at runtime:
 * {@code ./gradlew runGameTest -PwithDrawers}. Without it these tests pass without checking anything.
 */
@GameTestGroup(path = "portfixes")
public class TestExtendedDrawers {

	static Block drawer(String id) {
		return BuiltInRegistries.BLOCK.get(Mods.EXTENDED_DRAWERS.rl(id));
	}

	static void insert(CreateGameTestHelper helper, BlockPos pos, ItemStack stack) {
		IItemHandler handler = helper.itemStorageAt(pos);
		ItemStack rest = stack;
		for (int i = 0; i < handler.getSlots() && !rest.isEmpty(); i++)
			rest = handler.insertItem(i, rest, false);
		helper.assertTrue(rest.isEmpty(), "drawer at " + pos + " did not take " + stack);
	}

	/**
	 * Mount, save and load (as a contraption does), change the contents while mounted, then unmount into a freshly
	 * placed drawer: contents and settings must match, for normal and compacting drawers.
	 */
	@GameTest(template = "empty", timeoutTicks = 20)
	public static void drawerMountRoundTrip(CreateGameTestHelper helper) {
		if (!Mods.EXTENDED_DRAWERS.isLoaded()) {
			helper.succeed();
			return;
		}
		RegistryOps<Tag> ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);

		// quad drawer: 3 kinds, take 50 cobblestone out while mounted, put 5 diamonds in
		BlockPos quad = new BlockPos(1, 1, 1);
		helper.setBlock(quad, drawer("quad_drawer"));
		insert(helper, quad, new ItemStack(Items.COBBLESTONE, 200));
		insert(helper, quad, new ItemStack(Items.IRON_INGOT, 100));
		insert(helper, quad, new ItemStack(Items.REDSTONE, 37));
		MountedItemStorage mounted = remount(helper, ops, quad);
		helper.assertTrue(mounted instanceof DrawerMountedStorage, "quad drawer not mounted as a drawer: " + mounted);
		long total = 0;
		for (int i = 0; i < mounted.getSlots(); i++)
			total += mounted.getStackInSlot(i).getCount();
		helper.assertTrue(total == 337, "mounted quad drawer shows " + total + " items, expected 337");
		int taken = 0;
		for (int i = 0; i < mounted.getSlots() && taken < 50; i++)
			if (mounted.getStackInSlot(i).is(Items.COBBLESTONE))
				taken += mounted.extractItem(i, 50 - taken, false).getCount();
		helper.assertTrue(taken == 50, "took " + taken + " cobblestone from the mounted drawer");
		ItemStack rest = new ItemStack(Items.DIAMOND, 5);
		for (int i = 0; i < mounted.getSlots() && !rest.isEmpty(); i++)
			rest = mounted.insertItem(i, rest, false);
		helper.assertTrue(rest.isEmpty(), "mounted drawer refused diamonds");
		helper.assertTrue(((DrawerMountedStorage) mounted).isDirty(), "changes not marked for client sync");
		mounted = reload(helper, ops, mounted);
		unmountIntoFresh(helper, quad, mounted);
		Object2LongMap<Item> after = helper.getItemContent(quad);
		helper.assertTrue(after.getLong(Items.COBBLESTONE) == 150 && after.getLong(Items.IRON_INGOT) == 100
			&& after.getLong(Items.REDSTONE) == 37 && after.getLong(Items.DIAMOND) == 5, "quad drawer after unmount: " + after);

		// compacting drawer: 18 iron ingots stay 18 iron ingots
		BlockPos compacting = new BlockPos(3, 1, 1);
		helper.setBlock(compacting, drawer("compacting_drawer"));
		insert(helper, compacting, new ItemStack(Items.IRON_INGOT, 18));
		Object2LongMap<Item> before = helper.getItemContent(compacting);
		MountedItemStorage mountedCompacting = reload(helper, ops, remount(helper, ops, compacting));
		helper.assertTrue(mountedCompacting.getSlots() > 0, "mounted compacting drawer has no slots");
		unmountIntoFresh(helper, compacting, mountedCompacting);
		Object2LongMap<Item> afterCompacting = helper.getItemContent(compacting);
		helper.assertTrue(afterCompacting.equals(before), "compacting drawer " + before + " became " + afterCompacting);
		helper.succeed();
	}

	private static MountedItemStorage remount(CreateGameTestHelper helper, RegistryOps<Tag> ops, BlockPos pos) {
		BlockPos abs = helper.absolutePos(pos);
		BlockState state = helper.getBlockState(pos);
		BlockEntity be = helper.getLevel().getBlockEntity(abs);
		MountedItemStorageType<?> type = MountedItemStorageType.REGISTRY.get(state.getBlock());
		helper.assertTrue(type != null, "no mounted storage type for " + state);
		MountedItemStorage storage = type.mount(helper.getLevel(), state, abs, be);
		helper.assertTrue(storage != null, "drawer did not mount");
		return storage;
	}

	private static MountedItemStorage reload(CreateGameTestHelper helper, RegistryOps<Tag> ops, MountedItemStorage storage) {
		Tag saved = MountedItemStorage.CODEC.encodeStart(ops, storage).getOrThrow();
		return MountedItemStorage.CODEC.parse(ops, saved).getOrThrow();
	}

	/** Like disassembly: a new drawer is placed from the assembly-time block, then the storage is unmounted into it. */
	private static void unmountIntoFresh(CreateGameTestHelper helper, BlockPos pos, MountedItemStorage storage) {
		BlockPos abs = helper.absolutePos(pos);
		BlockState state = helper.getBlockState(pos);
		helper.getLevel().removeBlockEntity(abs);
		helper.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR);
		helper.setBlock(pos, state);
		storage.unmount(helper.getLevel(), state, abs, helper.getLevel().getBlockEntity(abs));
	}
}
