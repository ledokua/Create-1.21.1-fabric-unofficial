package com.simibubi.create.foundation.entity;

import net.minecraft.network.RegistryFriendlyByteBuf;

/**
 * Entities that need extra data sent with their spawn packet (Create-owned; was NeoForge's). The server side
 * is a mixin on {@code ServerEntity#sendPairingData} appending a {@link ComplexSpawnPayload} to the
 * vanilla spawn bundle; the client applies it as part of that bundle ({@link ComplexSpawnPayload#handleInBundle}).
 */
public interface IEntityWithComplexSpawn {

	void writeSpawnData(RegistryFriendlyByteBuf buffer);

	void readSpawnData(RegistryFriendlyByteBuf additionalData);
}
