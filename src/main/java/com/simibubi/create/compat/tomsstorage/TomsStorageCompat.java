package com.simibubi.create.compat.tomsstorage;

import org.jetbrains.annotations.Nullable;

import com.simibubi.create.api.behaviour.interaction.MovingInteractionBehaviour;
import com.simibubi.create.api.registry.SimpleRegistry;
import com.simibubi.create.compat.Mods;
import com.tom.storagemod.Content;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;

/**
 * [Fabric port] Tom's Simple Storage on contraptions: its storage terminal, and Extended Drawers' access point when that
 * mod is installed too, open a terminal over the contraption's storage when clicked while moving. Looked up lazily
 * (a provider), since Create initializes before those mods register their blocks.
 */
public final class TomsStorageCompat {
	private TomsStorageCompat() {}

	public static void init() {
		TerminalInteraction interaction = new TerminalInteraction();
		MovingInteractionBehaviour.REGISTRY.registerProvider(new SimpleRegistry.Provider<>() {
			@Override
			@Nullable
			public MovingInteractionBehaviour get(Block block) {
				if (block == Content.terminal.get())
					return interaction;
				if (Mods.EXTENDED_DRAWERS.isLoaded() && Mods.EXTENDED_DRAWERS.rl("access_point").equals(BuiltInRegistries.BLOCK.getKey(block)))
					return interaction;
				return null;
			}
		});
	}
}
