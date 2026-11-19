package com.simibubi.create.infrastructure.gametest.tests;

import static com.simibubi.create.infrastructure.gametest.tests.TestExtendedDrawers.drawer;
import static com.simibubi.create.infrastructure.gametest.tests.TestExtendedDrawers.insert;

import com.simibubi.create.compat.Mods;
import com.simibubi.create.infrastructure.gametest.CreateGameTestHelper;
import com.simibubi.create.infrastructure.gametest.GameTestGroup;

import it.unimi.dsi.fastutil.objects.Object2LongMap;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** [Fabric port] Extended Drawers on a moving contraption; see {@link TestExtendedDrawers}. */
@GameTestGroup(path = "contraptions")
public class TestExtendedDrawersContraption {

	/**
	 * Same contraption as {@code mountedItemExtract}, with a quad drawer in place of the barrel: the portable storage
	 * interface must empty the moving drawer, and the drawer must still be empty once placed back.
	 */
	@GameTest(template = "mounted_item_extract", timeoutTicks = CreateGameTestHelper.TWENTY_SECONDS)
	public static void drawerOnContraptionIsExtracted(CreateGameTestHelper helper) {
		if (!Mods.EXTENDED_DRAWERS.isLoaded()) {
			helper.succeed();
			return;
		}
		BlockPos barrel = new BlockPos(1, 3, 2);
		helper.getLevel().removeBlockEntity(helper.absolutePos(barrel)); // don't spill the barrel's items
		helper.setBlock(barrel, drawer("quad_drawer"));
		insert(helper, barrel, new ItemStack(Items.COBBLESTONE, 12));
		insert(helper, barrel, new ItemStack(Items.IRON_INGOT, 8));
		insert(helper, barrel, new ItemStack(Items.REDSTONE, 4));
		Object2LongMap<Item> content = helper.getItemContent(barrel);
		helper.assertTrue(content.getLong(Items.COBBLESTONE) == 12, "drawer setup failed: " + content);

		BlockPos lever = new BlockPos(1, 5, 1);
		helper.pullLever(lever);
		BlockPos outputPos = new BlockPos(4, 2, 1);
		helper.succeedWhen(() -> {
			helper.assertContentPresent(content, outputPos);
			helper.powerLever(lever);
			helper.assertBlockPresent(drawer("quad_drawer"), barrel);
			helper.assertContainerEmpty(barrel);
		});
	}

}
